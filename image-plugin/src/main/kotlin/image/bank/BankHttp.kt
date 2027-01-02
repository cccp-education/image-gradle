package image.bank

import image.provider.HttpStatus
import image.provider.ImageHttp
import image.provider.ImageHttpResponse
import image.provider.header
import java.io.IOException

internal const val DEFAULT_RETRY_MAX_ATTEMPTS = 3
internal const val DEFAULT_RETRY_BASE_DELAY_MILLIS = 500L
internal const val DEFAULT_MAX_DOWNLOAD_BYTES = 25_000_000L
private const val UNAUTHORIZED = 401
private const val FORBIDDEN = 403
private const val MILLIS_PER_SECOND = 1000L

internal fun parseRetryAfterSeconds(value: String?): Long? = value?.trim()?.toLongOrNull()?.takeIf { it >= 0 }

internal fun rateLimitSuffix(response: ImageHttpResponse): String {
    val remaining = response.header("X-Ratelimit-Remaining")
    val limit = response.header("X-Ratelimit-Limit")
    val retryAfter = response.header("Retry-After")
    val parts =
        buildList {
            when {
                !remaining.isNullOrBlank() && !limit.isNullOrBlank() ->
                    add("X-Ratelimit-Remaining=$remaining/$limit")
                !remaining.isNullOrBlank() -> add("X-Ratelimit-Remaining=$remaining")
            }
            if (!retryAfter.isNullOrBlank()) add("Retry-After=$retryAfter")
        }
    return if (parts.isEmpty()) "" else " (${parts.joinToString(", ")})"
}

internal class ImageBankHttp(
    private val http: ImageHttp,
    private val maxAttempts: Int = DEFAULT_RETRY_MAX_ATTEMPTS,
    private val baseDelayMillis: Long = DEFAULT_RETRY_BASE_DELAY_MILLIS,
    private val sleeper: (Long) -> Unit = { Thread.sleep(it) },
) {
    init {
        require(maxAttempts > 0) { "maxAttempts must be positive: $maxAttempts" }
        require(baseDelayMillis >= 0) { "baseDelayMillis must not be negative: $baseDelayMillis" }
    }

    fun get(
        url: String,
        headers: Map<String, String> = emptyMap(),
        bank: String,
    ): ImageHttpResponse {
        var attempt = 1
        while (true) {
            val response =
                try {
                    http.get(url, headers)
                } catch (e: IOException) {
                    if (attempt < maxAttempts) {
                        sleeper(backoffMillis(attempt))
                        attempt++
                        continue
                    }
                    throw ImageBankException("$bank network error: ${e.message ?: "I/O error"}", e)
                }
            if (HttpStatus.isSuccess(response.status)) return response
            if (isRetryable(response.status) && attempt < maxAttempts) {
                sleeper(retryDelayMillis(response, attempt))
                attempt++
            } else {
                fail(response, bank)
            }
        }
    }

    private fun isRetryable(status: Int): Boolean =
        status == HttpStatus.TOO_MANY_REQUESTS ||
            status in HttpStatus.SERVER_ERROR_MIN..HttpStatus.SERVER_ERROR_MAX

    private fun fail(
        response: ImageHttpResponse,
        bank: String,
    ): Nothing =
        throw when (response.status) {
            UNAUTHORIZED -> ImageBankException("$bank unauthorized HTTP 401 (invalid access key)")
            FORBIDDEN -> ImageBankException("$bank forbidden HTTP 403${rateLimitSuffix(response)}")
            HttpStatus.TOO_MANY_REQUESTS ->
                ImageBankException("$bank rate limited HTTP 429${rateLimitSuffix(response)}")
            else -> ImageBankException("$bank HTTP ${response.status}${rateLimitSuffix(response)}")
        }

    private fun retryDelayMillis(
        response: ImageHttpResponse,
        attempt: Int,
    ): Long {
        val retryAfter = parseRetryAfterSeconds(response.header("Retry-After"))
        return retryAfter?.let { it * MILLIS_PER_SECOND } ?: backoffMillis(attempt)
    }

    private fun backoffMillis(attempt: Int): Long = baseDelayMillis * attempt
}
