package image.bank

import image.provider.FakeImageHttp
import image.provider.ImageHttpResponse
import image.provider.header
import image.provider.jsonResponse
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ImageBankHttpTest {
    private fun errorResponse(
        status: Int,
        headers: Map<String, String> = emptyMap(),
    ): ImageHttpResponse = ImageHttpResponse(status, ByteArray(0), "application/json", headers)

    @Test
    fun `response headers are looked up case insensitively`() {
        val response = ImageHttpResponse(200, ByteArray(0), "text/plain", mapOf("X-Ratelimit-Remaining" to "42"))

        assertEquals("42", response.header("x-ratelimit-remaining"))
        assertNull(response.header("Retry-After"))
        assertTrue(ImageHttpResponse(200, ByteArray(0), "text/plain").headers.isEmpty())
    }

    @Test
    fun `retry after parses non negative seconds only`() {
        assertEquals(30L, parseRetryAfterSeconds(" 30 "))
        assertEquals(0L, parseRetryAfterSeconds("0"))
        assertNull(parseRetryAfterSeconds(null))
        assertNull(parseRetryAfterSeconds(""))
        assertNull(parseRetryAfterSeconds("-1"))
        assertNull(parseRetryAfterSeconds("soon"))
    }

    @Test
    fun `get retries a rate limited response honoring retry after`() {
        val http = FakeImageHttp()
        http.enqueue(
            errorResponse(
                429,
                mapOf("Retry-After" to "7", "X-Ratelimit-Remaining" to "0", "X-Ratelimit-Limit" to "50"),
            ),
        )
        http.enqueue(jsonResponse("""{"ok":true}"""))
        val sleeps = mutableListOf<Long>()
        val client = ImageBankHttp(http, maxAttempts = 3, baseDelayMillis = 10, sleeper = { sleeps += it })

        val response = client.get("https://api.unsplash.com/search/photos", emptyMap(), "unsplash")

        assertEquals(200, response.status)
        assertEquals(2, http.requests.size)
        assertEquals(listOf(7000L), sleeps)
    }

    @Test
    fun `get retries server errors with a growing backoff`() {
        val http = FakeImageHttp()
        http.enqueue(errorResponse(503))
        http.enqueue(errorResponse(502))
        http.enqueue(jsonResponse("""{"ok":true}"""))
        val sleeps = mutableListOf<Long>()
        val client = ImageBankHttp(http, maxAttempts = 3, baseDelayMillis = 25, sleeper = { sleeps += it })

        val response = client.get("https://example.org/image", emptyMap(), "bank")

        assertEquals(200, response.status)
        assertEquals(3, http.requests.size)
        assertEquals(listOf(25L, 50L), sleeps)
    }

    @Test
    fun `get stops after the bounded number of server error retries`() {
        val http = FakeImageHttp()
        repeat(3) { http.enqueue(errorResponse(503)) }
        val client = ImageBankHttp(http, maxAttempts = 3, baseDelayMillis = 0, sleeper = {})

        val error = assertFailsWith<ImageBankException> { client.get("https://example.org", emptyMap(), "bank") }

        assertEquals(3, http.requests.size)
        assertTrue(error.message!!.contains("HTTP 503"))
    }

    @Test
    fun `get retries a transient network error with bounded attempts`() {
        val http = FakeImageHttp()
        http.enqueueFailure(java.io.IOException("connection reset"))
        http.enqueue(jsonResponse("""{"ok":true}"""))
        val sleeps = mutableListOf<Long>()
        val client = ImageBankHttp(http, maxAttempts = 3, baseDelayMillis = 20, sleeper = { sleeps += it })

        val response = client.get("https://example.org/search", emptyMap(), "bank")

        assertEquals(200, response.status)
        assertEquals(2, http.requests.size)
        assertEquals(listOf(20L), sleeps)
    }

    @Test
    fun `get fails after exhausting transient network errors`() {
        val http = FakeImageHttp()
        repeat(3) { http.enqueueFailure(java.io.IOException("connection reset")) }
        val client = ImageBankHttp(http, maxAttempts = 3, baseDelayMillis = 0, sleeper = {})

        val error = assertFailsWith<ImageBankException> { client.get("https://example.org", emptyMap(), "bank") }

        assertEquals(3, http.requests.size)
        assertTrue(error.message!!.contains("network error"))
    }

    @Test
    fun `401 fails explicitly without retrying and never leaks the key`() {
        val http = FakeImageHttp()
        http.enqueue(errorResponse(401))
        val sleeps = mutableListOf<Long>()
        val client = ImageBankHttp(http, maxAttempts = 3, baseDelayMillis = 1, sleeper = { sleeps += it })

        val error =
            assertFailsWith<ImageBankException> {
                client.get(
                    "https://api.unsplash.com/search/photos",
                    mapOf("Authorization" to "Client-ID super-secret-key"),
                    "unsplash",
                )
            }

        assertEquals(1, http.requests.size)
        assertTrue(sleeps.isEmpty())
        assertTrue(error.message!!.contains("unauthorized"))
        assertFalse(error.message!!.contains("super-secret-key"))
    }

    @Test
    fun `403 fails immediately with the rate limit metadata`() {
        val http = FakeImageHttp()
        http.enqueue(
            errorResponse(
                403,
                mapOf("X-Ratelimit-Remaining" to "0", "X-Ratelimit-Limit" to "50", "Retry-After" to "12"),
            ),
        )
        val client = ImageBankHttp(http, maxAttempts = 3, baseDelayMillis = 1, sleeper = {})

        val error = assertFailsWith<ImageBankException> { client.get("https://example.org", emptyMap(), "unsplash") }

        assertEquals(1, http.requests.size)
        assertTrue(error.message!!.contains("forbidden"))
        assertTrue(error.message!!.contains("X-Ratelimit-Remaining=0/50"))
        assertTrue(error.message!!.contains("Retry-After=12"))
    }

    @Test
    fun `429 fails after bounded attempts and exposes the rate limit metadata`() {
        val http = FakeImageHttp()
        repeat(3) {
            http.enqueue(errorResponse(429, mapOf("Retry-After" to "1", "X-Ratelimit-Remaining" to "0")))
        }
        val sleeps = mutableListOf<Long>()
        val client = ImageBankHttp(http, maxAttempts = 3, baseDelayMillis = 1, sleeper = { sleeps += it })

        val error = assertFailsWith<ImageBankException> { client.get("https://example.org", emptyMap(), "unsplash") }

        assertEquals(3, http.requests.size)
        assertEquals(listOf(1000L, 1000L), sleeps)
        assertTrue(error.message!!.contains("rate limited HTTP 429"))
        assertTrue(error.message!!.contains("Retry-After=1"))
        assertTrue(error.message!!.contains("X-Ratelimit-Remaining=0"))
    }

    @Test
    fun `a not found response is not retried`() {
        val http = FakeImageHttp()
        http.enqueue(errorResponse(404))
        val client = ImageBankHttp(http, maxAttempts = 3, baseDelayMillis = 1, sleeper = {})

        val error = assertFailsWith<ImageBankException> { client.get("https://example.org", emptyMap(), "bank") }

        assertEquals(1, http.requests.size)
        assertTrue(error.message!!.contains("HTTP 404"))
    }

    @Test
    fun `default bank config exposes conforming unsplash values`() {
        val config = ImageBanksConfig()

        assertEquals("cccp-education", config.unsplashUtmSource)
        assertEquals("relevant", config.unsplashOrderBy)
        assertEquals("high", config.unsplashContentFilter)
        assertEquals("en", config.unsplashLang)
        assertEquals(3, config.retryMaxAttempts)
        assertTrue(config.retryBaseDelayMillis > 0)
    }

    @Test
    fun `bank config rejects invalid retry settings`() {
        assertFailsWith<IllegalArgumentException> { ImageBanksConfig(retryMaxAttempts = 0) }
        assertFailsWith<IllegalArgumentException> { ImageBanksConfig(retryBaseDelayMillis = -1) }
    }
}
