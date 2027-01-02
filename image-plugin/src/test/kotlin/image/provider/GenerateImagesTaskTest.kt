package image.provider

import image.ImageExtension
import image.ImageGenerationException
import image.ImagePlugin
import org.gradle.api.Project
import org.gradle.testfixtures.ProjectBuilder
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.io.File
import javax.imageio.ImageIO
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class GenerateImagesTaskTest {
    @TempDir
    lateinit var tempDir: File

    private fun pngBytes(): ByteArray {
        val image = BufferedImage(64, 64, BufferedImage.TYPE_INT_RGB)
        val output = ByteArrayOutputStream()
        ImageIO.write(image, "png", output)
        return output.toByteArray()
    }

    private fun project(): Project = ProjectBuilder.builder().build().also { it.plugins.apply(ImagePlugin::class.java) }

    private fun planFile(entries: String): File = File(tempDir, "plan.json").also { it.writeText(entries) }

    private fun task(
        project: Project,
        plan: File,
        outDir: File,
    ): GenerateImagesTask {
        val task = project.tasks.getByName("generateImages") as GenerateImagesTask
        task.planFile.set(plan)
        task.outputDir.set(project.layout.dir(project.providers.provider { outDir }))
        task.manifestFile.set(File(outDir, "manifest.json"))
        task.budgetFile.set(File(outDir, "budget.txt"))
        return task
    }

    @Test
    fun `plugin registers generateImages`() {
        val project = project()
        assertTrue(project.tasks.findByName("generateImages") != null)
        val extension = project.extensions.getByType(ImageExtension::class.java)
        assertEquals("build/images/plan.json", extension.planFile.get())
        assertEquals(false, extension.planForce.get())
    }

    @Test
    fun `generates all entries writes provenance and skips existing outputs`() {
        val project = project()
        val outDir = File(tempDir, "out")
        val plan =
            planFile(
                """
                [
                  {"id":"hero","prompt":"a red fox"},
                  {"id":"og","prompt":"a forest","purpose":"THUMBNAIL","seed":7}
                ]
                """.trimIndent(),
            )
        val task = task(project, plan, outDir)
        val http = FakeImageHttp()
        http.enqueue(imageResponse(pngBytes(), "image/png"))
        http.enqueue(imageResponse(pngBytes(), "image/png"))
        task.http = http
        task.env = { null }

        task.generate()

        assertTrue(File(outDir, "hero.png").isFile)
        assertTrue(File(outDir, "og.png").isFile)
        assertTrue(File(outDir, "hero.provenance.json").isFile)
        assertTrue(File(outDir, "og.provenance.json").isFile)
        val manifest = File(outDir, "manifest.json").readText()
        assertTrue(manifest.contains("\"generated\":2"))
        assertEquals(2, http.requests.size)

        task.generate()

        val skippedManifest = File(outDir, "manifest.json").readText()
        assertTrue(skippedManifest.contains("\"skipped\":2"))
        assertEquals(2, http.requests.size)
    }

    @Test
    fun `batch generation uses the configured provider environment variable name`() {
        val project = project()
        val extension = project.extensions.getByType(ImageExtension::class.java)
        extension.provider.set("huggingface")
        extension.providerEnv.set(mapOf("huggingface" to "MY_HF_TOKEN"))
        val outDir = File(tempDir, "env-out")
        val plan = planFile("""[{"id":"one","prompt":"a red fox"}]""")
        val task = task(project, plan, outDir)
        val http = FakeImageHttp()
        http.enqueue(imageResponse(pngBytes(), "image/png"))
        task.http = http
        task.env = { key -> if (key == "MY_HF_TOKEN") "token-2" else null }

        task.generate()

        assertTrue(File(outDir, "one.png").isFile)
        assertEquals("Bearer token-2", http.requests.single().headers["Authorization"])
    }

    @Test
    fun `invalid plan fails`() {
        val project = project()
        val outDir = File(tempDir, "out")
        val task = task(project, planFile("""[{"id":"x","prompt":"a"},{"id":"x","prompt":"b"}]"""), outDir)
        task.http = FakeImageHttp()
        task.env = { null }

        assertFailsWith<ImageGenerationException> { task.generate() }
    }
}
