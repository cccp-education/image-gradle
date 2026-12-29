package image.scenarios

import image.ImageAsset
import image.ImageBudget
import image.ImageDimensions
import image.ImageFormat
import image.ImageGenerationException
import image.ImageGenerator
import image.ImageProvider
import image.ImagePurpose
import image.ImageRasterDeriver
import image.ImageRequest
import image.ProviderKeyPool
import image.provider.DEFAULT_IMAGE_PROVIDER_ORDER
import image.provider.FakeImageHttp
import image.provider.FalImageProvider
import image.provider.ImageProviderResolver
import image.provider.ImageProvidersConfig
import image.provider.imageResponse
import image.provider.jsonResponse
import io.cucumber.java.Before
import io.cucumber.java.en.Given
import io.cucumber.java.en.Then
import io.cucumber.java.en.When
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import javax.imageio.ImageIO
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class ImageWorld {
    var http = FakeImageHttp()
    var falProvider: FalImageProvider? = null
    var generator: ImageGenerator? = null
    var env: Map<String, String> = emptyMap()
    var asset: ImageAsset? = null
    var error: Throwable? = null
    var providers: List<ImageProvider> = emptyList()
    var attempts = 0
    var sourceBytes: ByteArray = ByteArray(0)
    var derivedDimensions: Pair<Int, Int> = 0 to 0

    fun reset() {
        http = FakeImageHttp()
        falProvider = null
        generator = null
        env = emptyMap()
        asset = null
        error = null
        providers = emptyList()
        attempts = 0
        sourceBytes = ByteArray(0)
        derivedDimensions = 0 to 0
    }
}

class ImageSteps(
    private val world: ImageWorld,
) {
    @Before
    fun resetWorld() {
        world.reset()
    }

    @Given("a fal provider with the key from the environment")
    fun aFalProvider() {
        world.falProvider =
            FalImageProvider(
                keys = ProviderKeyPool(listOf("fal-key")),
                model = "fal-ai/flux/schnell",
                http = world.http,
                sleeper = {},
            )
    }

    @Given("a generation response at {string}")
    fun aGenerationResponse(url: String) {
        world.http.enqueue(jsonResponse("""{"images":[{"url":"$url"}]}"""))
    }

    @Given("the download returns a PNG image")
    fun theDownloadReturnsPng() {
        world.http.enqueue(imageResponse(byteArrayOf(1, 2, 3), "image/png"))
    }

    @Given("the download returns HTTP {int}")
    fun theDownloadReturnsStatus(status: Int) {
        world.http.enqueue(imageResponse(status = status))
    }

    @Given("the generation call fails with an I/O timeout")
    fun theGenerationTimesOut() {
        world.http.enqueueFailure(IOException("request timed out"))
    }

    @When("I generate an image for {string}")
    fun iGenerateAnImage(prompt: String) {
        val request = ImageRequest.forPurpose(prompt, ImagePurpose.OG_CARD)
        try {
            val provider = world.falProvider
            if (provider != null) {
                world.asset = provider.generate(request)
            } else {
                val generator = world.generator ?: return
                world.asset = generator.generate(request)
            }
        } catch (e: Exception) {
            world.error = e
        }
    }

    @Then("the asset provider is {string}")
    fun theAssetProviderIs(provider: String) {
        assertEquals(provider, world.asset?.provider)
    }

    @Then("the asset bytes are the downloaded image")
    fun theAssetBytesAreDownloaded() {
        assertContentEquals(byteArrayOf(1, 2, 3), world.asset?.bytes)
    }

    @Then("the generation fails with {string}")
    fun theGenerationFailsWith(message: String) {
        val error = world.error
        assertNotNull(error)
        assertTrue(error.message!!.contains(message))
    }

    @Then("exactly {int} HTTP request was made")
    fun exactlyOneHttpRequest(count: Int) {
        assertEquals(count, world.http.requests.size)
    }

    @Then("exactly {int} HTTP requests were made")
    fun exactlyHttpRequests(count: Int) {
        assertEquals(count, world.http.requests.size)
    }

    @Given("all provider credentials are available")
    fun allCredentialsAvailable() {
        world.env =
            mapOf(
                "FAL_KEY" to "fal",
                "HF_TOKEN" to "hf",
                "QWEN_API_KEY" to "qwen",
                "CLOUDFLARE_ACCOUNT_ID" to "account",
                "CLOUDFLARE_API_TOKEN" to "cf",
                "GEMINI_API_KEY" to "gemini",
            )
    }

    @When("the providers are resolved")
    fun theProvidersAreResolved() {
        world.providers =
            ImageProviderResolver.resolve(
                ImageProvidersConfig(),
                { key -> world.env[key] },
                world.http,
                sleeper = {},
            )
    }

    @Then("the provider order is {string}")
    fun theProviderOrderIs(order: String) {
        assertEquals(order.split(","), world.providers.map { it.id })
        assertEquals(DEFAULT_IMAGE_PROVIDER_ORDER, world.providers.map { it.id })
    }

    @Given("a daily budget of {int} and two failing providers")
    fun aDailyBudget(limit: Int) {
        val first = failingProvider("first")
        val second = failingProvider("second")
        world.generator = ImageGenerator(listOf(first, second), ImageBudget(limit))
    }

    @Then("exactly {int} provider attempt was made")
    fun exactlyProviderAttempt(count: Int) {
        assertEquals(count, world.attempts)
    }

    @Given("a source PNG image of {int}x{int}")
    fun aSourcePng(
        width: Int,
        height: Int,
    ) {
        world.sourceBytes = pngBytes(width, height)
    }

    @When("I derive an OG card")
    fun iDeriveAnOgCard() {
        val derived = ImageRasterDeriver.derive(world.sourceBytes, ImageDimensions.ogCard(), ImageFormat.PNG)
        val image = ImageIO.read(ByteArrayInputStream(derived))
        assertNotNull(image)
        world.derivedDimensions = image.width to image.height
    }

    @Then("the derived image is {int}x{int}")
    fun theDerivedImageIs(
        width: Int,
        height: Int,
    ) {
        assertEquals(width to height, world.derivedDimensions)
    }

    private fun failingProvider(id: String): ImageProvider =
        object : ImageProvider {
            override val id: String = id

            override fun generate(request: ImageRequest): ImageAsset {
                world.attempts += 1
                throw ImageGenerationException("$id failed")
            }
        }

    private fun pngBytes(
        width: Int,
        height: Int,
    ): ByteArray {
        val image = BufferedImage(width, height, BufferedImage.TYPE_INT_RGB)
        val output = ByteArrayOutputStream()
        ImageIO.write(image, "png", output)
        return output.toByteArray()
    }
}
