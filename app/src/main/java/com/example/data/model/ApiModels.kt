package com.example.data.model

data class BackendHealth(
    val healthy: Boolean,
    val statusText: String,
    val latencyMs: Long,
    val configuredModel: String? = null,
    val rawMessage: String = "",
)

data class ClaudeModelInfo(
    val id: String,
    val label: String,
    val description: String = "",
    val isDefault: Boolean = false,
)

data class ChatApiMessage(
    val role: String,
    val content: String,
)

data class ApiUsage(
    val inputTokens: Long = 0L,
    val outputTokens: Long = 0L,
    val totalTokens: Long = inputTokens + outputTokens,
)

data class ChatApiResult(
    val reply: String,
    val model: String,
    val usage: ApiUsage = ApiUsage(),
    val latencyMs: Long = 0L,
)

sealed class BackendException(
    message: String,
    val httpCode: Int? = null,
    val errorCode: String? = null,
) : Exception(message) {
    class NotAuthenticated :
        BackendException("Please sign in with Google before using AI features.")

    class TokenRetrievalFailed(detail: String) :
        BackendException(detail.ifBlank { "Unable to verify your Firebase login token. Please sign in again." })

    class SessionExpired(detail: String = "Your session expired. Please sign in again.", errorCode: String? = null) :
        BackendException(detail.ifBlank { "Your session expired. Please sign in again." }, 401, errorCode)

    class ProjectMismatch(detail: String, errorCode: String? = null) :
        BackendException(detail.ifBlank { "Firebase project mismatch between app and backend." }, 401, errorCode)

    class Forbidden(detail: String, errorCode: String? = null) :
        BackendException(detail.ifBlank { "Access denied by backend." }, 403, errorCode)

    class RateLimited(detail: String, errorCode: String? = null) :
        BackendException(detail.ifBlank { "Rate limit reached. Please wait a moment and retry." }, 429, errorCode)

    class Timeout :
        BackendException("The backend took too long to respond (Render may be waking up). Please try again.")

    class Network(detail: String) :
        BackendException(detail.ifBlank { "Network error. Check your connection and try again." })

    class Server(code: Int, detail: String, errorCode: String? = null) :
        BackendException(detail.ifBlank { "Backend error (HTTP $code). Please retry." }, code, errorCode)

    class InvalidResponse(detail: String) :
        BackendException(detail.ifBlank { "Unexpected response from backend." })
}
