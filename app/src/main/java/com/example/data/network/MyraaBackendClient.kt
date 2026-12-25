package com.example.data.network

import com.example.BuildConfig
import com.example.data.model.ApiUsage
import com.example.data.model.AppLanguage
import com.example.data.model.BackendException
import com.example.data.model.BackendHealth
import com.example.data.model.ChatApiMessage
import com.example.data.model.ChatApiResult
import com.example.data.model.ClaudeModelInfo
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.SocketTimeoutException
import java.util.concurrent.TimeUnit

class MyraaBackendClient(
    private val baseUrl: String = BuildConfig.MYRAA_BACKEND_URL.trimEnd('/'),
) {
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .callTimeout(110, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    private suspend fun getFirebaseIdToken(forceRefresh: Boolean): String {
        val user = Firebase.auth.currentUser ?: throw BackendException.NotAuthenticated()
        val tokenResult = try {
            user.getIdToken(forceRefresh).await()
        } catch (e: Exception) {
            throw BackendException.SessionExpired()
        }
        return tokenResult.token?.takeIf { it.isNotBlank() }
            ?: throw BackendException.SessionExpired()
    }

    suspend fun checkHealth(): Result<BackendHealth> = withContext(Dispatchers.IO) {
        val start = System.currentTimeMillis()
        try {
            val request = Request.Builder()
                .url("$baseUrl/api/health")
                .get()
                .header("Accept", "application/json")
                .build()

            client.newCall(request).execute().use { response ->
                val latency = System.currentTimeMillis() - start
                val bodyStr = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return@withContext Result.failure(mapHttpError(response.code, bodyStr))
                }
                val json = try { JSONObject(bodyStr) } catch (_: Exception) { null }
                val statusText = json?.optString("status")?.takeIf { it.isNotBlank() }
                    ?: if (response.isSuccessful) "online" else "unknown"
                val model = json?.optString("model")?.takeIf { it.isNotBlank() }
                    ?: json?.optString("defaultModel")?.takeIf { it.isNotBlank() }
                    ?: json?.optString("configuredModel")?.takeIf { it.isNotBlank() }
                val message = json?.optString("message").orEmpty()
                    .ifBlank { json?.optString("service").orEmpty() }
                Result.success(
                    BackendHealth(
                        healthy = true,
                        statusText = statusText,
                        latencyMs = latency,
                        configuredModel = model,
                        rawMessage = message.take(200),
                    )
                )
            }
        } catch (e: SocketTimeoutException) {
            Result.failure(BackendException.Timeout())
        } catch (e: IOException) {
            Result.failure(BackendException.Network(e.localizedMessage ?: "Unable to reach backend."))
        } catch (e: Exception) {
            Result.failure(BackendException.InvalidResponse(e.localizedMessage ?: "Health check failed."))
        }
    }

    suspend fun fetchModels(): Result<List<ClaudeModelInfo>> = withContext(Dispatchers.IO) {
        try {
            val token = try { getFirebaseIdToken(forceRefresh = false) } catch (_: Exception) { null }
            val requestBuilder = Request.Builder()
                .url("$baseUrl/api/models")
                .get()
                .header("Accept", "application/json")
            if (token != null) {
                requestBuilder.header("Authorization", "Bearer $token")
            }

            client.newCall(requestBuilder.build()).execute().use { response ->
                val bodyStr = response.body?.string().orEmpty()
                if (response.code == 401 && token != null) {
                    // Retry once with refreshed ID token
                    val freshToken = getFirebaseIdToken(forceRefresh = true)
                    val retryReq = Request.Builder()
                        .url("$baseUrl/api/models")
                        .get()
                        .header("Accept", "application/json")
                        .header("Authorization", "Bearer $freshToken")
                        .build()
                    client.newCall(retryReq).execute().use { retryRes ->
                        val retryBody = retryRes.body?.string().orEmpty()
                        if (!retryRes.isSuccessful) {
                            return@withContext Result.failure(mapHttpError(retryRes.code, retryBody))
                        }
                        return@withContext Result.success(parseModels(retryBody))
                    }
                }
                if (!response.isSuccessful) {
                    return@withContext Result.failure(mapHttpError(response.code, bodyStr))
                }
                Result.success(parseModels(bodyStr))
            }
        } catch (e: BackendException) {
            Result.failure(e)
        } catch (e: SocketTimeoutException) {
            Result.failure(BackendException.Timeout())
        } catch (e: IOException) {
            Result.failure(BackendException.Network(e.localizedMessage ?: "Unable to fetch models."))
        } catch (e: Exception) {
            Result.failure(BackendException.InvalidResponse(e.localizedMessage ?: "Failed to parse models."))
        }
    }

    suspend fun sendChat(
        messages: List<ChatApiMessage>,
        systemPrompt: String?,
        model: String?,
        language: AppLanguage,
        maxTokens: Int = 4096,
    ): Result<ChatApiResult> = withContext(Dispatchers.IO) {
        val start = System.currentTimeMillis()
        try {
            if (messages.isEmpty()) {
                return@withContext Result.failure(BackendException.InvalidResponse("Message cannot be empty."))
            }
            val token = getFirebaseIdToken(forceRefresh = false)
            val result = executeChatCall(
                token = token,
                messages = messages,
                systemPrompt = systemPrompt,
                model = model,
                language = language,
                maxTokens = maxTokens,
                startTime = start,
            )
            if (result.exceptionOrNull() is BackendException.SessionExpired) {
                val refreshedToken = getFirebaseIdToken(forceRefresh = true)
                return@withContext executeChatCall(
                    token = refreshedToken,
                    messages = messages,
                    systemPrompt = systemPrompt,
                    model = model,
                    language = language,
                    maxTokens = maxTokens,
                    startTime = start,
                )
            }
            result
        } catch (e: BackendException) {
            Result.failure(e)
        } catch (e: SocketTimeoutException) {
            Result.failure(BackendException.Timeout())
        } catch (e: IOException) {
            Result.failure(BackendException.Network(e.localizedMessage ?: "Connection failed."))
        } catch (e: Exception) {
            Result.failure(BackendException.InvalidResponse(e.localizedMessage ?: "Chat request failed."))
        }
    }

    private fun executeChatCall(
        token: String,
        messages: List<ChatApiMessage>,
        systemPrompt: String?,
        model: String?,
        language: AppLanguage,
        maxTokens: Int,
        startTime: Long,
    ): Result<ChatApiResult> {
        val msgArray = JSONArray().apply {
            messages.forEach { m ->
                put(
                    JSONObject().apply {
                        put("role", if (m.role == "assistant") "assistant" else "user")
                        put("content", m.content)
                    }
                )
            }
        }
        val bodyJson = JSONObject().apply {
            put("messages", msgArray)
            // Provide latest prompt as `message` too for maximum compatibility with Express backends
            put("message", messages.last().content)
            if (!systemPrompt.isNullOrBlank()) {
                put("system", systemPrompt)
            }
            if (!model.isNullOrBlank()) {
                put("model", model)
            }
            put("language", language.code)
            put("max_tokens", maxTokens.coerceIn(256, 8192))
        }

        val request = Request.Builder()
            .url("$baseUrl/api/chat")
            .post(bodyJson.toString().toRequestBody(jsonMediaType))
            .header("Accept", "application/json")
            .header("Content-Type", "application/json")
            .header("Authorization", "Bearer $token")
            .build()

        client.newCall(request).execute().use { response ->
            val latency = System.currentTimeMillis() - startTime
            val bodyStr = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                return Result.failure(mapHttpError(response.code, bodyStr))
            }
            return try {
                val parsed = parseChatResponse(bodyStr, model.orEmpty(), latency)
                Result.success(parsed)
            } catch (e: Exception) {
                Result.failure(
                    BackendException.InvalidResponse(
                        e.localizedMessage ?: "Could not parse Claude response."
                    )
                )
            }
        }
    }

    private fun parseModels(raw: String): List<ClaudeModelInfo> {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return emptyList()

        val list = mutableListOf<ClaudeModelInfo>()
        if (trimmed.startsWith("[")) {
            parseModelArray(JSONArray(trimmed), null, list)
            return list
        }
        val obj = JSONObject(trimmed)
        val defaultId = obj.optString("defaultModel").takeIf { it.isNotBlank() }
            ?: obj.optString("default").takeIf { it.isNotBlank() }
            ?: obj.optString("model").takeIf { it.isNotBlank() }

        val array = obj.optJSONArray("models")
            ?: obj.optJSONArray("data")
            ?: obj.optJSONArray("availableModels")
        if (array != null) {
            parseModelArray(array, defaultId, list)
        } else if (defaultId != null) {
            list.add(
                ClaudeModelInfo(
                    id = defaultId,
                    label = formatModelLabel(defaultId),
                    description = "Configured on backend",
                    isDefault = true,
                )
            )
        }
        return list
    }

    private fun parseModelArray(
        arr: JSONArray,
        defaultId: String?,
        out: MutableList<ClaudeModelInfo>,
    ) {
        for (i in 0 until arr.length()) {
            val item = arr.opt(i)
            when (item) {
                is String -> {
                    if (item.isNotBlank()) {
                        out.add(
                            ClaudeModelInfo(
                                id = item,
                                label = formatModelLabel(item),
                                isDefault = item == defaultId || i == 0 && defaultId == null,
                            )
                        )
                    }
                }
                is JSONObject -> {
                    val id = item.optString("id").ifBlank { item.optString("name") }
                    if (id.isNotBlank()) {
                        out.add(
                            ClaudeModelInfo(
                                id = id,
                                label = item.optString("display_name")
                                    .ifBlank { item.optString("label") }
                                    .ifBlank { formatModelLabel(id) },
                                description = item.optString("description"),
                                isDefault = item.optBoolean("default", false) || id == defaultId,
                            )
                        )
                    }
                }
            }
        }
    }

    private fun parseChatResponse(
        raw: String,
        fallbackModel: String,
        latencyMs: Long,
    ): ChatApiResult {
        val obj = JSONObject(raw)
        val reply = extractReplyText(obj)
        if (reply.isBlank()) {
            throw IllegalStateException("Backend returned an empty response.")
        }
        val model = obj.optString("model").takeIf { it.isNotBlank() } ?: fallbackModel
        val usageObj = obj.optJSONObject("usage")
        val inputTokens = usageObj?.optLong("input_tokens", 0L)
            ?.takeIf { it > 0L }
            ?: usageObj?.optLong("inputTokens", 0L)
            ?: usageObj?.optLong("prompt_tokens", 0L)
            ?: 0L
        val outputTokens = usageObj?.optLong("output_tokens", 0L)
            ?.takeIf { it > 0L }
            ?: usageObj?.optLong("outputTokens", 0L)
            ?: usageObj?.optLong("completion_tokens", 0L)
            ?: 0L

        return ChatApiResult(
            reply = reply,
            model = model,
            usage = ApiUsage(inputTokens = inputTokens, outputTokens = outputTokens),
            latencyMs = latencyMs,
        )
    }

    private fun extractReplyText(obj: JSONObject): String {
        for (key in listOf("reply", "response", "text", "answer", "output")) {
            val s = obj.optString(key)
            if (s.isNotBlank()) return s
        }
        val messageVal = obj.opt("message")
        if (messageVal is String && messageVal.isNotBlank()) return messageVal
        if (messageVal is JSONObject) {
            val inner = extractReplyText(messageVal)
            if (inner.isNotBlank()) return inner
        }
        val contentVal = obj.opt("content")
        if (contentVal is String && contentVal.isNotBlank()) return contentVal
        if (contentVal is JSONArray) {
            val sb = StringBuilder()
            for (i in 0 until contentVal.length()) {
                val block = contentVal.optJSONObject(i)
                if (block != null) {
                    val t = block.optString("text")
                    if (t.isNotBlank()) {
                        if (sb.isNotEmpty()) sb.append("\n")
                        sb.append(t)
                    }
                }
            }
            if (sb.isNotEmpty()) return sb.toString()
        }
        val dataObj = obj.optJSONObject("data")
        if (dataObj != null) {
            return extractReplyText(dataObj)
        }
        return ""
    }

    private fun mapHttpError(code: Int, body: String): BackendException {
        val cleanMsg = extractSafeErrorMessage(body)
        return when (code) {
            401 -> BackendException.SessionExpired()
            403 -> BackendException.Forbidden(cleanMsg)
            429 -> BackendException.RateLimited(cleanMsg)
            else -> BackendException.Server(code, cleanMsg)
        }
    }

    private fun extractSafeErrorMessage(body: String): String {
        return try {
            val json = JSONObject(body)
            val err = json.optString("error").ifBlank { json.optString("message") }
            // Never leak stack traces, keys, or bearer tokens
            if (err.contains("sk-ant-", ignoreCase = true) ||
                err.contains("Bearer ", ignoreCase = true) ||
                err.contains("ANTHROPIC_API_KEY", ignoreCase = true)
            ) {
                "Backend reported a configuration error."
            } else {
                err.take(220)
            }
        } catch (_: Exception) {
            ""
        }
    }

    private fun formatModelLabel(id: String): String =
        id.split("-").joinToString(" ") { part ->
            if (part.all { it.isDigit() }) part else part.replaceFirstChar { it.uppercase() }
        }
}
