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

sealed class BackendException(message: String, val httpCode: Int? = null) : Exception(message) {
    class NotAuthenticated : BackendException("Please sign in with Google to contact Claude.")
    class SessionExpired : BackendException("Your session expired. Please sign in again.", 401)
    class Forbidden(detail: String) : BackendException(detail.ifBlank { "Access denied by backend." }, 403)
    class RateLimited(detail: String) : BackendException(detail.ifBlank { "Rate limit reached. Please wait a moment and retry." }, 429)
    class Timeout : BackendException("The backend took too long to respond (Render may be waking up). Please try again.")
    class Network(detail: String) : BackendException(detail.ifBlank { "Network error. Check your connection and try again." })
    class Server(code: Int, detail: String) : BackendException(detail.ifBlank { "Backend error (HTTP $code). Please retry." }, code)
    class InvalidResponse(detail: String) : BackendException(detail.ifBlank { "Unexpected response from backend." })
}
