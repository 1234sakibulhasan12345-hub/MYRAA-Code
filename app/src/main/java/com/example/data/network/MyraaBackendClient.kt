package com.example.data.network

import com.example.BuildConfig
import com.example.data.model.ApiUsage
import com.example.data.model.AppLanguage
import com.example.data.model.BackendException
import com.example.data.model.BackendHealth
import com.example.data.model.ChatApiMessage
import com.example.data.model.ChatApiResult
import com.example.data.model.ClaudeModelInfo
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.SocketTimeoutException
import java.util.concurrent.TimeUnit

/**
 * Ensures no request using the authenticated client ever leaves the device
 * without a non-blank `Authorization: Bearer <token>` header.
 * Never logs or exposes the token itself.
 */
class FirebaseAuthHeaderInterceptor : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val authHeader = request.header("Authorization")
        if (authHeader.isNullOrBlank() || !authHeader.startsWith("Bearer ") ||
            authHeader.removePrefix("Bearer ").isBlank()
        ) {
            throw IOException("Missing Bearer Firebase ID token.")
        }
        return chain.proceed(request)
    }
}

class MyraaBackendClient(
    private val baseUrl: String = BuildConfig.MYRAA_BACKEND_URL.trimEnd('/'),
    private val tokenProvider: suspend (forceRefresh: Boolean) -> String = { forceRefresh ->
        fetchFirebaseBearerToken(forceRefresh)
    },
    extraNetworkInterceptor: Interceptor? = null,
) {
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .callTimeout(110, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .addInterceptor(FirebaseAuthHeaderInterceptor())
        .addNetworkInterceptor(FirebaseAuthHeaderInterceptor())
        .apply {
            if (extraNetworkInterceptor != null) {
                addInterceptor(extraNetworkInterceptor)
            }
        }
        .build()

    /**
     * Retrieves the actual Firebase Authentication ID token for the currently signed-in user.
     * Never returns a Google OAuth access token, Google Sign-In ID token, UID, refresh token, or API key.
     * Throws [BackendException.NotAuthenticated] if no user is signed in, or
     * [BackendException.TokenRetrievalFailed] if Firebase fails to provide a token.
     */
    suspend fun getFirebaseBearerToken(forceRefresh: Boolean = false): String =
        tokenProvider(forceRefresh)

    /**
     * Executes every backend call with a freshly awaited Firebase ID token attached as
     * `Authorization: Bearer <FIREBASE_ID_TOKEN>`.
     * Retries once with `forceRefresh = true` if the backend returns HTTP 401.
     */
    private suspend fun <T> executeAuthenticated(
        buildRequest: (token: String) -> Request,
        parseSuccess: (statusCode: Int, body: String, latencyMs: Long) -> T,
    ): Result<T> = withContext(Dispatchers.IO) {
        val start = System.currentTimeMillis()
        try {
            val token = getFirebaseBearerToken(forceRefresh = false)
            val firstReq = buildRequest(token)
            val firstAttempt = client.newCall(firstReq).execute().use { response ->
                val latency = System.currentTimeMillis() - start
                val bodyStr = response.body?.string().orEmpty()
                if (response.code == 401) {
                    val mapped = mapHttpError(response.code, bodyStr)
                    if (mapped is BackendException.ProjectMismatch) {
                        return@withContext Result.failure(mapped)
                    }
                    null to mapped
                } else if (!response.isSuccessful) {
                    return@withContext Result.failure(mapHttpError(response.code, bodyStr))
                } else {
                    parseSuccess(response.code, bodyStr, latency) to null
                }
            }

            if (firstAttempt.first != null) {
                return@withContext Result.success(firstAttempt.first!!)
            }

            // HTTP 401: force-refresh Firebase ID token once and retry with the new token
            val refreshedToken = getFirebaseBearerToken(forceRefresh = true)
            val retryReq = buildRequest(refreshedToken)
            client.newCall(retryReq).execute().use { retryResponse ->
                val latency = System.currentTimeMillis() - start
                val retryBody = retryResponse.body?.string().orEmpty()
                if (!retryResponse.isSuccessful) {
                    return@withContext Result.failure(mapHttpError(retryResponse.code, retryBody))
                }
                Result.success(parseSuccess(retryResponse.code, retryBody, latency))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: BackendException) {
            Result.failure(e)
        } catch (e: SocketTimeoutException) {
            Result.failure(BackendException.Timeout())
        } catch (e: IOException) {
            val msg = e.message.orEmpty()
            if (msg.contains("Missing Bearer Firebase ID token", ignoreCase = true)) {
                Result.failure(BackendException.NotAuthenticated())
            } else {
                Result.failure(BackendException.Network(e.localizedMessage ?: "Connection failed."))
            }
        } catch (e: Exception) {
            Result.failure(BackendException.InvalidResponse(e.localizedMessage ?: "Request failed."))
        }
    }

    private fun authenticatedRequestBuilder(url: String, token: String): Request.Builder {
        require(token.isNotBlank()) { "Firebase ID token unavailable." }
        return Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .header("Authorization", "Bearer $token")
    }

    suspend fun checkHealth(): Result<BackendHealth> = executeAuthenticated(
        buildRequest = { token ->
            authenticatedRequestBuilder("$baseUrl/api/health", token)
                .get()
                .build()
        },
        parseSuccess = { _, bodyStr, latency ->
            val json = try { JSONObject(bodyStr) } catch (_: Exception) { null }
            val statusText = json?.optString("status")?.takeIf { it.isNotBlank() } ?: "online"
            val model = json?.optString("model")?.takeIf { it.isNotBlank() }
                ?: json?.optString("defaultModel")?.takeIf { it.isNotBlank() }
                ?: json?.optString("configuredModel")?.takeIf { it.isNotBlank() }
            val message = json?.optString("message").orEmpty()
                .ifBlank { json?.optString("service").orEmpty() }
            BackendHealth(
                healthy = true,
                statusText = statusText,
                latencyMs = latency,
                configuredModel = model,
                rawMessage = message.take(200),
            )
        },
    )

    suspend fun fetchModels(): Result<List<ClaudeModelInfo>> = executeAuthenticated(
        buildRequest = { token ->
            authenticatedRequestBuilder("$baseUrl/api/models", token)
                .get()
                .build()
        },
        parseSuccess = { _, bodyStr, _ ->
            parseModels(bodyStr)
        },
    )

    suspend fun sendChat(
        messages: List<ChatApiMessage>,
        systemPrompt: String?,
        model: String?,
        language: AppLanguage,
        maxTokens: Int = 4096,
    ): Result<ChatApiResult> {
        if (messages.isEmpty()) {
            return Result.failure(BackendException.InvalidResponse("Message cannot be empty."))
        }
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
        val payloadString = bodyJson.toString()

        return executeAuthenticated(
            buildRequest = { token ->
                authenticatedRequestBuilder("$baseUrl/api/chat", token)
                    .header("Content-Type", "application/json")
                    .post(payloadString.toRequestBody(jsonMediaType))
                    .build()
            },
            parseSuccess = { _, bodyStr, latency ->
                parseChatResponse(bodyStr, model.orEmpty(), latency)
            },
        )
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
                                isDefault = item == defaultId || (i == 0 && defaultId == null),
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
        val (cleanMsg, errorCode) = extractSafeErrorDetails(body)
        return when (code) {
            401 -> if (cleanMsg.contains("does not match project", ignoreCase = true)) {
                BackendException.ProjectMismatch(
                    detail = cleanMsg,
                    errorCode = errorCode,
                )
            } else {
                BackendException.SessionExpired(
                    detail = cleanMsg.ifBlank { "Your session expired. Please sign in again." },
                    errorCode = errorCode,
                )
            }
            403 -> BackendException.Forbidden(cleanMsg, errorCode)
            429 -> BackendException.RateLimited(cleanMsg, errorCode)
            else -> BackendException.Server(code, cleanMsg, errorCode)
        }
    }

    private fun formatModelLabel(id: String): String =
        id.split("-").joinToString(" ") { part ->
            if (part.all { it.isDigit() }) part else part.replaceFirstChar { it.uppercase() }
        }

    companion object {
        private val leakedBearerTokenRegex = Regex("Bearer\\s+[A-Za-z0-9._\\-]{16,}", RegexOption.IGNORE_CASE)

        /**
         * Safely retrieves the signed-in Firebase user's ID token using coroutines.
         * Never returns a Google OAuth token, Google Sign-In token, UID, refresh token, or API key.
         */
        suspend fun fetchFirebaseBearerToken(forceRefresh: Boolean = false): String {
            val user = FirebaseAuth.getInstance().currentUser
                ?: throw BackendException.NotAuthenticated()
            val result = try {
                user.getIdToken(forceRefresh).await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                throw BackendException.TokenRetrievalFailed(
                    e.localizedMessage ?: "Failed to retrieve Firebase ID token."
                )
            }
            return result.token?.takeIf { it.isNotBlank() }
                ?: throw BackendException.TokenRetrievalFailed("Firebase ID token unavailable.")
        }

        internal fun extractSafeErrorDetails(body: String): Pair<String, String?> {
            return try {
                val json = JSONObject(body)
                val err = json.optString("error").ifBlank { json.optString("message") }
                val errorCode = json.optString("errorCode").takeIf { it.isNotBlank() }
                val safeMsg = when {
                    err.contains("sk-ant-", ignoreCase = true) ||
                        err.contains("ANTHROPIC_API_KEY", ignoreCase = true) ||
                        leakedBearerTokenRegex.containsMatchIn(err) ->
                        "Backend reported a configuration error."
                    else -> err.take(220)
                }
                safeMsg to errorCode
            } catch (_: Exception) {
                "" to null
            }
        }
    }
}
