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

class CloudflareFluxProviderTest {
    private val request =
        ImageRequest(
            prompt = "a red fox",
            dimensions = ImageDimensions.ogCard(),
            format = ImageFormat.PNG,
            purpose = ImagePurpose.OG_CARD,
            seed = 42L,
        )
    private val bytes = byteArrayOf(10, 20, 30)
    private val encoded = Base64.getEncoder().encodeToString(bytes)

    @Test
    fun `posts the prompt steps and seed and decodes the base64 image`() {
        val http = FakeImageHttp()
        http.enqueue(jsonResponse("""{"result":{"image":"$encoded"}}"""))
        val provider =
            CloudflareFluxProvider(
                "account",
                ProviderKeyPool(listOf("cf-token")),
                "@cf/black-forest-labs/flux-1-schnell",
                4,
                http,
                "https://api.cloudflare.com/client/v4",
            )

        val asset = provider.generate(request)

        assertEquals("cloudflare-flux", asset.provider)
        assertContentEquals(bytes, asset.bytes)
        assertEquals(request.dimensions, asset.dimensions)
        val call = http.requests.single()
        assertEquals(
            "https://api.cloudflare.com/client/v4/accounts/account/ai/run/@cf/black-forest-labs/flux-1-schnell",
            call.url,
        )
        assertEquals("Bearer cf-token", call.headers["Authorization"])
        val body = call.body!!
        assertTrue(body.contains("\"prompt\":\"a red fox\""))
        assertTrue(body.contains("\"steps\":4"))
        assertTrue(body.contains("\"seed\":42"))
    }

    @Test
    fun `an HTTP error fails`() {
        val http = FakeImageHttp()
        http.enqueue(jsonResponse("{}", status = 500))
        val provider = CloudflareFluxProvider("account", ProviderKeyPool(listOf("t")), http = http)
        assertFailsWith<ImageGenerationException> { provider.generate(request) }
    }

    @Test
    fun `invalid JSON fails`() {
        val http = FakeImageHttp()
        http.enqueue(jsonResponse("not json"))
        val provider = CloudflareFluxProvider("account", ProviderKeyPool(listOf("t")), http = http)
        assertFailsWith<ImageGenerationException> { provider.generate(request) }
    }

    @Test
    fun `a missing image fails`() {
        val http = FakeImageHttp()
        http.enqueue(jsonResponse("""{"result":{}}"""))
        val provider = CloudflareFluxProvider("account", ProviderKeyPool(listOf("t")), http = http)
        assertFailsWith<ImageGenerationException> { provider.generate(request) }
    }

    @Test
    fun `invalid base64 fails`() {
        val http = FakeImageHttp()
        http.enqueue(jsonResponse("""{"result":{"image":"***"}}"""))
        val provider = CloudflareFluxProvider("account", ProviderKeyPool(listOf("t")), http = http)
        assertFailsWith<ImageGenerationException> { provider.generate(request) }
    }

    @Test
    fun `missing credentials fail`() {
        val http = FakeImageHttp()
        val provider = CloudflareFluxProvider("account", ProviderKeyPool(emptyList()), http = http)
        assertFailsWith<ImageGenerationException> { provider.generate(request) }
    }
}
