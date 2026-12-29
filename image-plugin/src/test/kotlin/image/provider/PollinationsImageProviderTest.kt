package image.provider

import image.ImageDimensions
import image.ImageFormat
import image.ImageGenerationException
import image.ImagePurpose
import image.ImageRequest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class PollinationsImageProviderTest {
    private val request =
        ImageRequest(
            prompt = "a red fox",
            dimensions = ImageDimensions.ogCard(),
            format = ImageFormat.PNG,
            purpose = ImagePurpose.OG_CARD,
            seed = 7L,
        )

    @Test
    fun `builds the URL with encoded prompt dimensions seed and model`() {
        val http = FakeImageHttp()
        http.enqueue(imageResponse(byteArrayOf(4, 5)))
        val provider = PollinationsImageProvider("flux", http, "https://image.pollinations.ai")

        val asset = provider.generate(request)

        assertEquals("pollinations", asset.provider)
        assertEquals(request.dimensions, asset.dimensions)
        assertEquals(request.format, asset.format)
        assertEquals("a red fox", asset.prompt)
        assertContentEquals(byteArrayOf(4, 5), asset.bytes)
        val url = http.requests.single().url
        assertTrue(url.startsWith("https://image.pollinations.ai/prompt/a%20red%20fox?"))
        assertTrue(url.contains("width=1200"))
        assertTrue(url.contains("height=630"))
        assertTrue(url.contains("model=flux"))
        assertTrue(url.contains("seed=7"))
    }

    @Test
    fun `missing seed defaults to zero`() {
        val http = FakeImageHttp()
        http.enqueue(imageResponse())
        val provider = PollinationsImageProvider("flux", http)
        provider.generate(request.copy(seed = null))
        val url = http.requests.single().url
        assertTrue(url.contains("seed=0"))
    }

    @Test
    fun `a non 2xx status fails`() {
        val http = FakeImageHttp()
        http.enqueue(imageResponse(status = 500))
        val provider = PollinationsImageProvider("flux", http)
        val error = assertFailsWith<ImageGenerationException> { provider.generate(request) }
        assertTrue(error.message!!.contains("HTTP 500"))
    }

    @Test
    fun `the asset format follows the response content type`() {
        val http = FakeImageHttp()
        http.enqueue(imageResponse(contentType = "image/jpeg"))
        val provider = PollinationsImageProvider("flux", http)

        val asset = provider.generate(request)

        assertEquals(ImageFormat.JPEG, asset.format)
    }

    @Test
    fun `a non image content type fails`() {
        val http = FakeImageHttp()
        http.enqueue(imageResponse(contentType = "text/html"))
        val provider = PollinationsImageProvider("flux", http)
        assertFailsWith<ImageGenerationException> { provider.generate(request) }
    }
}
