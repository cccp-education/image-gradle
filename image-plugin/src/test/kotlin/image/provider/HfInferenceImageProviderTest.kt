package image.provider

import image.ImageDimensions
import image.ImageFormat
import image.ImageGenerationException
import image.ImagePurpose
import image.ImageRequest
import image.ProviderKeyPool
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class HfInferenceImageProviderTest {
    private val request =
        ImageRequest(
            prompt = "a red fox",
            dimensions = ImageDimensions.ogCard(),
            format = ImageFormat.PNG,
            purpose = ImagePurpose.OG_CARD,
            seed = 12L,
        )

    @Test
    fun `huggingface posts inputs with bearer token and returns the bytes`() {
        val http = FakeImageHttp()
        http.enqueue(imageResponse(byteArrayOf(7, 8), "image/png"))
        val provider =
            HuggingFaceImageProvider(
                ProviderKeyPool(listOf("hf-token")),
                "black-forest-labs/FLUX.1-schnell",
                http,
                "https://api-inference.huggingface.co/models",
            )

        val asset = provider.generate(request)

        assertEquals("huggingface", asset.provider)
        assertContentEquals(byteArrayOf(7, 8), asset.bytes)
        assertEquals(request.dimensions, asset.dimensions)
        assertEquals(request.format, asset.format)
        val call = http.requests.single()
        assertEquals("POST", call.method)
        assertEquals("https://api-inference.huggingface.co/models/black-forest-labs/FLUX.1-schnell", call.url)
        assertEquals("Bearer hf-token", call.headers["Authorization"])
        assertEquals("image/png", call.headers["Accept"])
        assertTrue(call.body!!.contains("\"inputs\":\"a red fox\""))
    }

    @Test
    fun `qwen-image shares the adapter with its own id and model`() {
        val http = FakeImageHttp()
        http.enqueue(imageResponse())
        val provider =
            QwenImageProvider(
                ProviderKeyPool(listOf("qwen-key")),
                "Qwen/Qwen-Image",
                http,
                "https://api-inference.huggingface.co/models",
            )

        val asset = provider.generate(request)

        assertEquals("qwen-image", asset.provider)
        val call = http.requests.single()
        assertEquals("https://api-inference.huggingface.co/models/Qwen/Qwen-Image", call.url)
        assertEquals("Bearer qwen-key", call.headers["Authorization"])
    }

    @Test
    fun `keys rotate between calls`() {
        val http = FakeImageHttp()
        http.enqueue(imageResponse())
        http.enqueue(imageResponse())
        val provider =
            HuggingFaceImageProvider(
                ProviderKeyPool(listOf("first", "second")),
                "model",
                http,
            )

        provider.generate(request)
        provider.generate(request)

        assertEquals(
            listOf("Bearer first", "Bearer second"),
            http.requests.map { it.headers["Authorization"] },
        )
    }

    @Test
    fun `missing credentials fail`() {
        val http = FakeImageHttp()
        val provider = HuggingFaceImageProvider(ProviderKeyPool(emptyList()), "model", http)
        val error = assertFailsWith<ImageGenerationException> { provider.generate(request) }
        assertTrue(error.message!!.contains("missing credentials"))
        assertTrue(http.requests.isEmpty())
    }

    @Test
    fun `an HTTP error fails`() {
        val http = FakeImageHttp()
        http.enqueue(imageResponse(status = 503, contentType = "application/json"))
        val provider = HuggingFaceImageProvider(ProviderKeyPool(listOf("token")), "model", http)
        val error = assertFailsWith<ImageGenerationException> { provider.generate(request) }
        assertTrue(error.message!!.contains("HTTP 503"))
    }

    @Test
    fun `a non image content type fails`() {
        val http = FakeImageHttp()
        http.enqueue(imageResponse(contentType = "application/json"))
        val provider = HuggingFaceImageProvider(ProviderKeyPool(listOf("token")), "model", http)
        assertFailsWith<ImageGenerationException> { provider.generate(request) }
    }
}
