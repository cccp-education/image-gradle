package image.provider

import image.ImageDimensions
import image.ImageFormat
import image.ImageGenerationException
import image.ImagePurpose
import image.ImageRequest
import image.ProviderKeyPool
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class FalImageProviderTest {
    private val request =
        ImageRequest(
            prompt = "a red fox",
            dimensions = ImageDimensions.ogCard(),
            format = ImageFormat.PNG,
            purpose = ImagePurpose.OG_CARD,
            seed = 42L,
        )
    private val bytes = byteArrayOf(5, 6, 7)

    private fun provider(
        http: FakeImageHttp,
        keys: ProviderKeyPool = ProviderKeyPool(listOf("fal-key")),
        attempts: Int = 3,
        backoffs: MutableList<Long> = mutableListOf(),
    ): FalImageProvider =
        FalImageProvider(
            keys = keys,
            model = "fal-ai/flux/schnell",
            http = http,
            baseUrl = "https://fal.run",
            downloadMaxAttempts = attempts,
            downloadBackoffMillis = 250L,
            sleeper = { backoffs += it },
        )

    @Test
    fun `posts the prompt dimensions and seed then downloads the image`() {
        val http = FakeImageHttp()
        http.enqueue(jsonResponse("""{"images":[{"url":"https://cdn.fal.ai/out.png"}]}"""))
        http.enqueue(imageResponse(bytes, "image/png"))

        val asset = provider(http).generate(request)

        assertEquals("fal", asset.provider)
        assertEquals(request.dimensions, asset.dimensions)
        assertEquals(request.format, asset.format)
        assertEquals(request.prompt, asset.prompt)
        assertContentEquals(bytes, asset.bytes)
        assertEquals(2, http.requests.size)
        val post = http.requests[0]
        assertEquals("POST", post.method)
        assertEquals("https://fal.run/fal-ai/flux/schnell", post.url)
        assertEquals("Key fal-key", post.headers["Authorization"])
        val body = post.body!!
        assertTrue(body.contains("\"prompt\":\"a red fox\""))
        assertTrue(body.contains("\"image_size\":{\"width\":1200,\"height\":630}"))
        assertTrue(body.contains("\"seed\":42"))
        val get = http.requests[1]
        assertEquals("GET", get.method)
        assertEquals("https://cdn.fal.ai/out.png", get.url)
    }

    @Test
    fun `the generation POST is never retried on timeout`() {
        val http = FakeImageHttp()
        http.enqueueFailure(IOException("request timed out"))

        val error = assertFailsWith<ImageGenerationException> { provider(http).generate(request) }

        assertTrue(error.message!!.contains("fal generation failed"))
        assertEquals(1, http.requests.size)
        assertEquals("POST", http.requests.single().method)
    }

    @Test
    fun `the generation POST is not retried on an HTTP error`() {
        val http = FakeImageHttp()
        http.enqueue(jsonResponse("{}", status = 500))

        assertFailsWith<ImageGenerationException> { provider(http).generate(request) }

        assertEquals(1, http.requests.size)
    }

    @Test
    fun `the download GET retries on 429 then succeeds`() {
        val http = FakeImageHttp()
        val backoffs = mutableListOf<Long>()
        http.enqueue(jsonResponse("""{"images":[{"url":"https://cdn.fal.ai/out.png"}]}"""))
        http.enqueue(imageResponse(status = 429))
        http.enqueue(imageResponse(bytes, "image/png"))

        val asset = provider(http, backoffs = backoffs).generate(request)

        assertContentEquals(bytes, asset.bytes)
        assertEquals(3, http.requests.size)
        assertEquals(listOf("POST", "GET", "GET"), http.requests.map { it.method })
        assertEquals(listOf(250L), backoffs)
    }

    @Test
    fun `the download GET retries on 503 and IOException with exponential backoff`() {
        val http = FakeImageHttp()
        val backoffs = mutableListOf<Long>()
        http.enqueue(jsonResponse("""{"images":[{"url":"https://cdn.fal.ai/out.png"}]}"""))
        http.enqueue(imageResponse(status = 503))
        http.enqueueFailure(IOException("connection reset"))
        http.enqueue(imageResponse(bytes, "image/png"))

        val asset = provider(http, attempts = 3, backoffs = backoffs).generate(request)

        assertContentEquals(bytes, asset.bytes)
        assertEquals(4, http.requests.size)
        assertEquals(listOf(250L, 500L), backoffs)
    }

    @Test
    fun `the download GET stops at the retry cap`() {
        val http = FakeImageHttp()
        val backoffs = mutableListOf<Long>()
        http.enqueue(jsonResponse("""{"images":[{"url":"https://cdn.fal.ai/out.png"}]}"""))
        http.enqueue(imageResponse(status = 503))
        http.enqueue(imageResponse(status = 503))
        http.enqueue(imageResponse(status = 503))

        val error =
            assertFailsWith<ImageGenerationException> {
                provider(http, attempts = 3, backoffs = backoffs).generate(request)
            }

        assertTrue(error.message!!.contains("after 3 attempts"))
        assertEquals(4, http.requests.size)
        assertEquals(listOf(250L, 500L), backoffs)
    }

    @Test
    fun `a non transient download status is not retried`() {
        val http = FakeImageHttp()
        val backoffs = mutableListOf<Long>()
        http.enqueue(jsonResponse("""{"images":[{"url":"https://cdn.fal.ai/out.png"}]}"""))
        http.enqueue(imageResponse(status = 404))

        assertFailsWith<ImageGenerationException> { provider(http, backoffs = backoffs).generate(request) }

        assertEquals(2, http.requests.size)
        assertTrue(backoffs.isEmpty())
    }

    @Test
    fun `a missing image url fails without downloading`() {
        val http = FakeImageHttp()
        http.enqueue(jsonResponse("""{"images":[]}"""))

        val error = assertFailsWith<ImageGenerationException> { provider(http).generate(request) }

        assertTrue(error.message!!.contains("no image"))
        assertEquals(1, http.requests.size)
    }

    @Test
    fun `a non image download fails`() {
        val http = FakeImageHttp()
        http.enqueue(jsonResponse("""{"images":[{"url":"https://cdn.fal.ai/out.png"}]}"""))
        http.enqueue(imageResponse(contentType = "text/html"))

        assertFailsWith<ImageGenerationException> { provider(http).generate(request) }
    }

    @Test
    fun `invalid JSON fails`() {
        val http = FakeImageHttp()
        http.enqueue(jsonResponse("not json"))

        assertFailsWith<ImageGenerationException> { provider(http).generate(request) }
    }

    @Test
    fun `missing credentials fail before any call`() {
        val http = FakeImageHttp()
        val error =
            assertFailsWith<ImageGenerationException> {
                provider(http, keys = ProviderKeyPool(emptyList())).generate(request)
            }
        assertTrue(error.message!!.contains("missing credentials"))
        assertTrue(http.requests.isEmpty())
    }

    @Test
    fun `keys rotate between generations`() {
        val http = FakeImageHttp()
        repeat(2) {
            http.enqueue(jsonResponse("""{"images":[{"url":"https://cdn.fal.ai/out.png"}]}"""))
            http.enqueue(imageResponse())
        }
        val rotating = provider(http, keys = ProviderKeyPool(listOf("first", "second")))

        rotating.generate(request)
        rotating.generate(request)

        assertEquals(
            listOf("Key first", "Key second"),
            http.requests.filter { it.method == "POST" }.map { it.headers["Authorization"] },
        )
    }

    @Test
    fun `invalid retry configuration is rejected`() {
        val http = FakeImageHttp()
        assertFailsWith<IllegalArgumentException> { provider(http, attempts = 0) }
    }
}
