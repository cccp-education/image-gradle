package image.provider

import image.ImageExtension
import image.ImagePlugin
import org.gradle.api.GradleException
import org.gradle.api.Project
import org.gradle.testfixtures.ProjectBuilder
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class GenerateImageTaskTest {
    private fun project(): Project = ProjectBuilder.builder().build().also { it.plugins.apply(ImagePlugin::class.java) }

    private fun pngBytes(
        width: Int,
        height: Int,
    ): ByteArray {
        val image = BufferedImage(width, height, BufferedImage.TYPE_INT_RGB)
        val output = ByteArrayOutputStream()
        ImageIO.write(image, "png", output)
        return output.toByteArray()
    }

    @Test
    fun `plugin registers generateImage and deriveImage`() {
        val project = project()
        assertNotNull(project.tasks.findByName("generateImage"))
        assertNotNull(project.tasks.findByName("deriveImage"))
    }

    @Test
    fun `extension exposes the image DSL defaults`() {
        val project = project()
        val extension = project.extensions.getByType(ImageExtension::class.java)
        assertEquals("build/images", extension.outputDir.get())
        assertEquals("ARTICLE", extension.purpose.get())
        assertEquals("PNG", extension.format.get())
        assertEquals("auto", extension.provider.get())
        assertEquals(
            listOf("pollinations", "huggingface", "qwen-image", "cloudflare-flux", "gemini", "fal"),
            extension.providerOrder.get(),
        )
        assertEquals(100, extension.dailyImageBudget.get())
    }

    @Test
    fun `default output path is deterministic under outputDir`() {
        val project = project()
        val extension = project.extensions.getByType(ImageExtension::class.java)
        extension.prompt.set("a red fox")
        val task = project.tasks.getByName("generateImage") as GenerateImageTask
        val output = task.output.get().asFile
        assertEquals(project.file("build/images").canonicalPath, output.parentFile.canonicalPath)
        assertTrue(Regex("image-[0-9a-f]{12}\\.png").matches(output.name))
        val again = (project.tasks.getByName("generateImage") as GenerateImageTask).output.get().asFile
        assertEquals(output, again)
    }

    @Test
    fun `generateImage writes the bytes returned by the provider`() {
        val project = project()
        val extension = project.extensions.getByType(ImageExtension::class.java)
        extension.prompt.set("a red fox")
        val task = project.tasks.getByName("generateImage") as GenerateImageTask
        val output = File(project.projectDir, "build/images/manual.png")
        task.output.set(output)
        val http = FakeImageHttp()
        val imageBytes = pngBytes(1024, 1024)
        http.enqueue(imageResponse(imageBytes, "image/png"))
        task.http = http
        task.env = { null }

        task.generate()

        assertTrue(output.exists())
        assertContentEquals(imageBytes, output.readBytes())
        val call = http.requests.single()
        assertTrue(call.url.contains("prompt/a%20red%20fox"))
        assertTrue(call.url.contains("width=1024"))
        assertTrue(call.url.contains("height=1024"))
    }

    @Test
    fun `explicit dimensions and seed are forwarded`() {
        val project = project()
        val extension = project.extensions.getByType(ImageExtension::class.java)
        extension.prompt.set("a red fox")
        extension.width.set(1200)
        extension.height.set(630)
        extension.seed.set(42L)
        val task = project.tasks.getByName("generateImage") as GenerateImageTask
        task.output.set(File(project.projectDir, "build/images/seed.png"))
        val http = FakeImageHttp()
        http.enqueue(imageResponse(pngBytes(1200, 630), "image/png"))
        task.http = http
        task.env = { null }

        task.generate()

        val url = http.requests.single().url
        assertTrue(url.contains("width=1200"))
        assertTrue(url.contains("height=630"))
        assertTrue(url.contains("seed=42"))
    }

    @Test
    fun `generateImage writes a provenance sidecar with the resolved provider and cache key`() {
        val project = project()
        val extension = project.extensions.getByType(ImageExtension::class.java)
        extension.prompt.set("a red fox")
        val task = project.tasks.getByName("generateImage") as GenerateImageTask
        val output = File(project.projectDir, "build/images/prov.png")
        val provenance = File(project.projectDir, "build/images/prov.provenance.json")
        task.output.set(output)
        task.provenanceFile.set(provenance)
        val http = FakeImageHttp()
        http.enqueue(imageResponse(pngBytes(1024, 1024), "image/png"))
        task.http = http
        task.env = { null }

        task.generate()

        assertTrue(provenance.exists())
        val json = provenance.readText()
        assertTrue(json.contains("pollinations"))
        assertTrue(json.contains("flux"))
        assertTrue(json.contains("cacheKey"))
        assertTrue(json.contains("ARTICLE"))
        assertTrue(json.contains("1024"))
        assertTrue(json.contains("costTier"))
        assertTrue(json.contains("attempts"))
        assertTrue(json.contains("budgetUsed"))
    }

    @Test
    fun `provider environment variable name can be overridden through the DSL`() {
        val project = project()
        val extension = project.extensions.getByType(ImageExtension::class.java)
        extension.prompt.set("a red fox")
        extension.provider.set("huggingface")
        extension.providerEnv.set(mapOf("huggingface" to "MY_HF_TOKEN"))
        val task = project.tasks.getByName("generateImage") as GenerateImageTask
        val output = File(project.projectDir, "build/images/hf-env.png")
        task.output.set(output)
        val http = FakeImageHttp()
        http.enqueue(imageResponse(pngBytes(1024, 1024), "image/png"))
        task.http = http
        task.env = { key -> if (key == "MY_HF_TOKEN") "token-1" else null }

        task.generate()

        assertTrue(output.exists())
        assertEquals("Bearer token-1", http.requests.single().headers["Authorization"])
    }

    @Test
    fun `a provider image with a mismatched size and format is normalized`() {
        val project = project()
        val extension = project.extensions.getByType(ImageExtension::class.java)
        extension.prompt.set("a red fox")
        val task = project.tasks.getByName("generateImage") as GenerateImageTask
        val output = File(project.projectDir, "build/images/normalized.png")
        task.output.set(output)
        val http = FakeImageHttp()
        http.enqueue(imageResponse(pngBytes(100, 100), "image/png"))
        task.http = http
        task.env = { null }

        task.generate()

        val image = ImageIO.read(ByteArrayInputStream(output.readBytes()))
        assertNotNull(image)
        assertEquals(1024, image.width)
        assertEquals(1024, image.height)
    }

    @Test
    fun `a blank prompt fails actionably`() {
        val project = project()
        val task = project.tasks.getByName("generateImage") as GenerateImageTask
        task.output.set(File(project.projectDir, "build/images/blank.png"))
        task.env = { null }
        val error = assertFailsWith<GradleException> { task.generate() }
        assertTrue(error.message!!.contains("prompt must not be blank"))
    }

    @Test
    fun `width without height fails`() {
        val project = project()
        val extension = project.extensions.getByType(ImageExtension::class.java)
        extension.prompt.set("a red fox")
        extension.width.set(100)
        val task = project.tasks.getByName("generateImage") as GenerateImageTask
        task.output.set(File(project.projectDir, "build/images/width-only.png"))
        task.env = { null }
        val error = assertFailsWith<GradleException> { task.generate() }
        assertTrue(error.message!!.contains("width and height must be set together"))
    }

    @Test
    fun `an unknown purpose fails`() {
        val project = project()
        val extension = project.extensions.getByType(ImageExtension::class.java)
        extension.prompt.set("a red fox")
        extension.purpose.set("POSTER")
        val task = project.tasks.getByName("generateImage") as GenerateImageTask
        task.output.set(File(project.projectDir, "build/images/unknown.png"))
        task.env = { null }
        assertFailsWith<GradleException> { task.generate() }
    }

    @Test
    fun `an explicit provider without credentials fails before any call`() {
        val project = project()
        val extension = project.extensions.getByType(ImageExtension::class.java)
        extension.prompt.set("a red fox")
        extension.provider.set("fal")
        val task = project.tasks.getByName("generateImage") as GenerateImageTask
        task.output.set(File(project.projectDir, "build/images/fal.png"))
        val http = FakeImageHttp()
        task.http = http
        task.env = { null }
        val error = assertFailsWith<GradleException> { task.generate() }
        assertTrue(error.message!!.contains("no image provider configured"))
        assertTrue(http.requests.isEmpty())
    }

    @Test
    fun `deriveImage crops the generated asset to the purpose dimensions`() {
        val project = project()
        val task = project.tasks.getByName("deriveImage") as DeriveImageTask
        val source = File(project.projectDir, "build/images/source.png")
        source.parentFile.mkdirs()
        source.writeBytes(pngBytes(300, 200))
        val output = File(project.projectDir, "build/images/og.png")
        task.source.set(source)
        task.purpose.set("OG_CARD")
        task.format.set("PNG")
        task.output.set(output)

        task.derive()

        val image = ImageIO.read(ByteArrayInputStream(output.readBytes()))
        assertNotNull(image)
        assertEquals(1200, image.width)
        assertEquals(630, image.height)
    }
}
