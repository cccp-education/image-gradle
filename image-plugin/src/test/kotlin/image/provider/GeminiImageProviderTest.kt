package image.provider

import image.ImageDimensions
import image.ImageFormat
import image.ImageGenerationException
import image.ImagePurpose
import image.ImageRequest
import image.ProviderKeyPool
import java.util.Base64
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class GeminiImageProviderTest {
    private val request =
        ImageRequest(
            prompt = "a red fox",
            dimensions = ImageDimensions.ogCard(),
            format = ImageFormat.PNG,
            purpose = ImagePurpose.OG_CARD,
        )
    private val bytes = byteArrayOf(1, 2, 3)
    private val encoded = Base64.getEncoder().encodeToString(bytes)

    @Test
    fun `posts generateContent with the key header and decodes inlineData`() {
        val http = FakeImageHttp()
        http.enqueue(
            jsonResponse(
                """
                {"candidates":[{"content":{"parts":[{"inlineData":{"data":"$encoded","mimeType":"image/png"}}]}}]}
                """.trimIndent(),
            ),
        )
        val provider = GeminiImageProvider(ProviderKeyPool(listOf("gem-key")), "gemini-2.5-flash-image", http)

        val asset = provider.generate(request)

        assertEquals("gemini", asset.provider)
        assertContentEquals(bytes, asset.bytes)
        val call = http.requests.single()
        assertEquals(
            "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash-image:generateContent",
            call.url,
        )
        assertEquals("gem-key", call.headers["x-goog-api-key"])
        val body = call.body!!
        assertTrue(body.contains("a red fox"))
        assertTrue(body.contains("responseModalities"))
        assertTrue(body.contains("IMAGE"))
    }

    @Test
    fun `accepts the snake case inline_data variant`() {
        val http = FakeImageHttp()
        http.enqueue(
            jsonResponse(
                """{"candidates":[{"content":{"parts":[{"inline_data":{"data":"$encoded"}}]}}]}""",
            ),
        )
        val provider = GeminiImageProvider(ProviderKeyPool(listOf("key")), http = http)
        assertContentEquals(bytes, provider.generate(request).bytes)
    }

    @Test
    fun `a missing image fails`() {
        val http = FakeImageHttp()
        http.enqueue(jsonResponse("""{"candidates":[{"content":{"parts":[{}]}}]}"""))
        val provider = GeminiImageProvider(ProviderKeyPool(listOf("key")), http = http)
        assertFailsWith<ImageGenerationException> { provider.generate(request) }
    }

    @Test
    fun `an HTTP error fails`() {
        val http = FakeImageHttp()
        http.enqueue(jsonResponse("{}", status = 429))
        val provider = GeminiImageProvider(ProviderKeyPool(listOf("key")), http = http)
        assertFailsWith<ImageGenerationException> { provider.generate(request) }
    }

    @Test
    fun `invalid JSON fails`() {
        val http = FakeImageHttp()
        http.enqueue(jsonResponse("nope"))
        val provider = GeminiImageProvider(ProviderKeyPool(listOf("key")), http = http)
        assertFailsWith<ImageGenerationException> { provider.generate(request) }
    }

    @Test
    fun `missing credentials fail`() {
        val http = FakeImageHttp()
        val provider = GeminiImageProvider(ProviderKeyPool(emptyList()), http = http)
        assertFailsWith<ImageGenerationException> { provider.generate(request) }
    }
}
