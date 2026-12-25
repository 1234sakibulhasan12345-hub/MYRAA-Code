package com.example

import com.example.data.model.AppLanguage
import com.example.data.model.BackendException
import com.example.data.model.ChatApiMessage
import com.example.data.network.FirebaseAuthHeaderInterceptor
import com.example.data.network.MyraaBackendClient
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.Request
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException
import java.net.InetSocketAddress
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MyraaBackendClientTest {

    private data class RecordedRequest(
        val method: String,
        val path: String,
        val authHeader: String?,
        val contentType: String?,
        val body: String,
    )

    private lateinit var server: HttpServer
    private lateinit var baseUrl: String
    private val recordedRequests = CopyOnWriteArrayList<RecordedRequest>()
    @Volatile
    private var responseHandler: (RecordedRequest) -> Pair<Int, String> = { 200 to "{}" }

    @Before
    fun setUp() {
        recordedRequests.clear()
        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/") { exchange ->
            val bodyBytes = exchange.requestBody.readBytes()
            val req = RecordedRequest(
                method = exchange.requestMethod,
                path = exchange.requestURI.path,
                authHeader = exchange.requestHeaders.getFirst("Authorization"),
                contentType = exchange.requestHeaders.getFirst("Content-Type"),
                body = String(bodyBytes, Charsets.UTF_8),
            )
            recordedRequests.add(req)
            val (code, respBody) = responseHandler(req)
            val outBytes = respBody.toByteArray(Charsets.UTF_8)
            exchange.responseHeaders.add("Content-Type", "application/json")
            exchange.sendResponseHeaders(code, outBytes.size.toLong())
            exchange.responseBody.use { it.write(outBytes) }
        }
        server.start()
        baseUrl = "http://127.0.0.1:${server.address.port}"
    }

    @After
    fun tearDown() {
        server.stop(0)
    }

    @Test
    fun checkHealth_attachesFirebaseBearerToken_andParsesResponse() = runTest {
        val forceRefreshFlags = mutableListOf<Boolean>()
        responseHandler = { 200 to """{"status":"ok","model":"claude-sonnet-4"}""" }

        val client = MyraaBackendClient(
            baseUrl = baseUrl,
            tokenProvider = { refresh ->
                forceRefreshFlags.add(refresh)
                "firebase-id-token-health"
            },
        )

        val result = client.checkHealth()
        assertTrue(result.isSuccess)
        val health = result.getOrThrow()
        assertTrue(health.healthy)
        assertEquals("ok", health.statusText)
        assertEquals("claude-sonnet-4", health.configuredModel)

        assertEquals(listOf(false), forceRefreshFlags)
        assertEquals(1, recordedRequests.size)
        val req = recordedRequests[0]
        assertEquals("GET", req.method)
        assertEquals("/api/health", req.path)
        assertEquals("Bearer firebase-id-token-health", req.authHeader)
    }

    @Test
    fun fetchModels_attachesFirebaseBearerToken_andParsesList() = runTest {
        responseHandler = {
            200 to """{"defaultModel":"claude-sonnet-4","models":[{"id":"claude-sonnet-4","display_name":"Claude Sonnet 4"}]}"""
        }

        val client = MyraaBackendClient(
            baseUrl = baseUrl,
            tokenProvider = { "firebase-id-token-models" },
        )

        val result = client.fetchModels()
        assertTrue(result.isSuccess)
        val models = result.getOrThrow()
        assertEquals(1, models.size)
        assertEquals("claude-sonnet-4", models[0].id)
        assertTrue(models[0].isDefault)

        assertEquals(1, recordedRequests.size)
        assertEquals("GET", recordedRequests[0].method)
        assertEquals("/api/models", recordedRequests[0].path)
        assertEquals("Bearer firebase-id-token-models", recordedRequests[0].authHeader)
    }

    @Test
    fun sendChat_attachesFirebaseBearerToken_andJsonContentType() = runTest {
        responseHandler = {
            200 to """{"reply":"Hello from Claude","model":"claude-sonnet-4","usage":{"input_tokens":12,"output_tokens":7}}"""
        }

        val client = MyraaBackendClient(
            baseUrl = baseUrl,
            tokenProvider = { "firebase-id-token-chat" },
        )

        val result = client.sendChat(
            messages = listOf(ChatApiMessage("user", "Say hi")),
            systemPrompt = "You are helpful",
            model = "claude-sonnet-4",
            language = AppLanguage.ENGLISH,
        )

        assertTrue(result.isSuccess)
        val chat = result.getOrThrow()
        assertEquals("Hello from Claude", chat.reply)
        assertEquals(12L, chat.usage.inputTokens)
        assertEquals(7L, chat.usage.outputTokens)

        assertEquals(1, recordedRequests.size)
        val req = recordedRequests[0]
        assertEquals("POST", req.method)
        assertEquals("/api/chat", req.path)
        assertEquals("Bearer firebase-id-token-chat", req.authHeader)
        assertNotNull(req.contentType)
        assertTrue(req.contentType!!.startsWith("application/json"))
        assertTrue(req.body.contains("Say hi"))
    }

    @Test
    fun notAuthenticated_abortsBeforeAnyHttpCall() = runTest {
        val client = MyraaBackendClient(
            baseUrl = baseUrl,
            tokenProvider = { throw BackendException.NotAuthenticated() },
        )

        assertTrue(client.checkHealth().exceptionOrNull() is BackendException.NotAuthenticated)
        assertTrue(client.fetchModels().exceptionOrNull() is BackendException.NotAuthenticated)
        assertTrue(
            client.sendChat(
                messages = listOf(ChatApiMessage("user", "Hi")),
                systemPrompt = null,
                model = null,
                language = AppLanguage.ENGLISH,
            ).exceptionOrNull() is BackendException.NotAuthenticated
        )

        assertEquals(0, recordedRequests.size)
    }

    @Test
    fun tokenRetrievalFailed_abortsBeforeAnyHttpCall_withMeaningfulError() = runTest {
        val client = MyraaBackendClient(
            baseUrl = baseUrl,
            tokenProvider = { throw BackendException.TokenRetrievalFailed("Firebase ID token unavailable.") },
        )

        val err = client.sendChat(
            messages = listOf(ChatApiMessage("user", "Hi")),
            systemPrompt = null,
            model = null,
            language = AppLanguage.ENGLISH,
        ).exceptionOrNull()

        assertTrue(err is BackendException.TokenRetrievalFailed)
        assertEquals("Firebase ID token unavailable.", err?.message)
        assertEquals(0, recordedRequests.size)
    }

    @Test
    fun http401_retriesOnceWithForceRefresh_andSucceeds() = runTest {
        val refreshArgs = mutableListOf<Boolean>()
        val attempt = AtomicInteger(0)
        responseHandler = {
            if (attempt.incrementAndGet() == 1) {
                401 to """{"error":"Missing Bearer Firebase ID token.","errorCode":"FIREBASE_AUTH_REQUIRED"}"""
            } else {
                200 to """{"reply":"Recovered","model":"claude-sonnet-4"}"""
            }
        }

        val client = MyraaBackendClient(
            baseUrl = baseUrl,
            tokenProvider = { forceRefresh ->
                refreshArgs.add(forceRefresh)
                if (forceRefresh) "fresh-firebase-token" else "stale-firebase-token"
            },
        )

        val result = client.sendChat(
            messages = listOf(ChatApiMessage("user", "Retry test")),
            systemPrompt = null,
            model = null,
            language = AppLanguage.ENGLISH,
        )

        assertTrue(result.isSuccess)
        assertEquals("Recovered", result.getOrThrow().reply)
        assertEquals(listOf(false, true), refreshArgs)
        assertEquals(2, recordedRequests.size)
        assertEquals("Bearer stale-firebase-token", recordedRequests[0].authHeader)
        assertEquals("Bearer fresh-firebase-token", recordedRequests[1].authHeader)
    }

    @Test
    fun http401Twice_returnsSessionExpiredWithFirebaseAuthRequiredCode() = runTest {
        responseHandler = {
            401 to """{"error":"Missing Bearer Firebase ID token.","errorCode":"FIREBASE_AUTH_REQUIRED"}"""
        }

        val client = MyraaBackendClient(
            baseUrl = baseUrl,
            tokenProvider = { if (it) "refreshed-token" else "initial-token" },
        )

        val err = client.checkHealth().exceptionOrNull()
        assertTrue(err is BackendException.SessionExpired)
        val backendErr = err as BackendException.SessionExpired
        assertEquals("FIREBASE_AUTH_REQUIRED", backendErr.errorCode)
        assertEquals("Missing Bearer Firebase ID token.", backendErr.message)
        assertEquals(2, recordedRequests.size)
    }

    @Test
    fun interceptor_rejectsRequestMissingBearerHeader() {
        val rawClient = OkHttpClient.Builder()
            .addInterceptor(FirebaseAuthHeaderInterceptor())
            .build()

        val missingReq = Request.Builder()
            .url("$baseUrl/api/health")
            .get()
            .build()

        var caught: IOException? = null
        try {
            rawClient.newCall(missingReq).execute().close()
        } catch (e: IOException) {
            caught = e
        }
        assertNotNull(caught)
        assertEquals("Missing Bearer Firebase ID token.", caught?.message)
        assertEquals(0, recordedRequests.size)
    }

    @Test
    fun interceptor_rejectsBlankBearerToken() {
        val rawClient = OkHttpClient.Builder()
            .addInterceptor(FirebaseAuthHeaderInterceptor())
            .build()

        val blankReq = Request.Builder()
            .url("$baseUrl/api/chat")
            .header("Authorization", "Bearer   ")
            .get()
            .build()

        var caught: IOException? = null
        try {
            rawClient.newCall(blankReq).execute().close()
        } catch (e: IOException) {
            caught = e
        }
        assertNotNull(caught)
        assertEquals(0, recordedRequests.size)
    }

    @Test
    fun extractSafeErrorDetails_preservesAuthPhrase_andRedactsSecrets() {
        val (authMsg, authCode) = MyraaBackendClient.extractSafeErrorDetails(
            """{"error":"Missing Bearer Firebase ID token.","errorCode":"FIREBASE_AUTH_REQUIRED"}"""
        )
        assertEquals("Missing Bearer Firebase ID token.", authMsg)
        assertEquals("FIREBASE_AUTH_REQUIRED", authCode)

        val (leakedTokenMsg, _) = MyraaBackendClient.extractSafeErrorDetails(
            """{"error":"Invalid Bearer eyJhbGciOiJSUzI1NiIsInR5cCI6IkpXVCJ9.abc123"}"""
        )
        assertEquals("Backend reported a configuration error.", leakedTokenMsg)

        val (leakedKeyMsg, _) = MyraaBackendClient.extractSafeErrorDetails(
            """{"error":"Bad key sk-ant-api03-secret"}"""
        )
        assertEquals("Backend reported a configuration error.", leakedKeyMsg)
    }

    @Test
    fun projectMismatch_doesNotRetry_andPreservesExactMessage() = runTest {
        val mismatchMsg = "Token audience 'com-aistudio-myraacode-k-5896f' does not match project 'gen-lang-client-0645829429'."
        responseHandler = {
            401 to """{"error":"$mismatchMsg","errorCode":"FIREBASE_AUTH_REQUIRED"}"""
        }

        val client = MyraaBackendClient(
            baseUrl = baseUrl,
            tokenProvider = { if (it) "refreshed" else "initial" },
        )

        val err = client.checkHealth().exceptionOrNull()
        assertTrue(err is BackendException.ProjectMismatch)
        val mismatch = err as BackendException.ProjectMismatch
        assertEquals(mismatchMsg, mismatch.message)
        assertEquals("FIREBASE_AUTH_REQUIRED", mismatch.errorCode)
        assertEquals(1, recordedRequests.size)
    }
}
