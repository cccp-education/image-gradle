package image.bank

import image.ImageExtension
import image.ImagePlugin
import image.provider.FakeImageHttp
import image.provider.imageResponse
import image.provider.jsonResponse
import org.gradle.api.GradleException
import org.gradle.api.Project
import org.gradle.testfixtures.ProjectBuilder
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class SourceImageTaskTest {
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
    fun `plugin registers sourceImage and DSL defaults`() {
        val project = project()
        assertNotNull(project.tasks.findByName("sourceImage"))
        val extension = project.extensions.getByType(ImageExtension::class.java)
        assertEquals("OG_CARD", extension.sourcePurpose.get())
        assertEquals("auto", extension.sourceBank.get())
        assertEquals(listOf("openverse", "wikimedia", "unsplash", "pexels", "pixabay"), extension.sourceBankOrder.get())
    }

    @Test
    fun `sourceImage downloads normalizes and writes the attribution sidecar`() {
        val project = project()
        val extension = project.extensions.getByType(ImageExtension::class.java)
        extension.sourceQuery.set("forest")
        val task = project.tasks.getByName("sourceImage") as SourceImageTask
        val output = File(project.projectDir, "build/images/sourced.png")
        task.output.set(output)
        val http = FakeImageHttp()
        http.enqueue(
            jsonResponse(
                """
                {"results":[{"id":"1","title":"Forest","creator":"Alice","url":"https://img/1.png",
                  "foreign_landing_url":"https://page/1","width":100,"height":100,
                  "license":"by","license_url":"https://cc/by"}]}
                """.trimIndent(),
            ),
        )
        http.enqueue(imageResponse(pngBytes(100, 100), "image/png"))
        task.http = http
        task.env = { null }

        task.source()

        assertTrue(output.exists())
        val image = ImageIO.read(ByteArrayInputStream(output.readBytes()))
        assertNotNull(image)
        assertEquals(1200, image.width)
        assertEquals(630, image.height)
        val sidecar = File(output.parentFile, "sourced.attribution.json")
        assertTrue(sidecar.exists())
        val json = sidecar.readText()
        assertTrue(json.contains("openverse"))
        assertTrue(json.contains("Alice"))
        assertTrue(json.contains("CC_BY"))
    }

    @Test
    fun `a blank query fails actionably`() {
        val project = project()
        val task = project.tasks.getByName("sourceImage") as SourceImageTask
        task.output.set(File(project.projectDir, "build/images/blank.png"))
        task.http = FakeImageHttp()
        task.env = { null }
        val error = assertFailsWith<GradleException> { task.source() }
        assertTrue(error.message!!.contains("source query must not be blank"))
    }

    @Test
    fun `only non commercial candidates fail without downloading`() {
        val project = project()
        val extension = project.extensions.getByType(ImageExtension::class.java)
        extension.sourceQuery.set("forest")
        extension.sourceBank.set("openverse")
        val task = project.tasks.getByName("sourceImage") as SourceImageTask
        task.output.set(File(project.projectDir, "build/images/nc.png"))
        val http = FakeImageHttp()
        http.enqueue(
            jsonResponse(
                """
                {"results":[{"id":"1","title":"Forest","creator":"Alice","url":"https://img/1.png",
                  "foreign_landing_url":"https://page/1","width":100,"height":100,
                  "license":"by-nc","license_url":"https://cc/by-nc"}]}
                """.trimIndent(),
            ),
        )
        task.http = http
        task.env = { null }

        val error = assertFailsWith<ImageBankException> { task.source() }

        assertTrue(error.message!!.contains("no image found"))
        assertEquals(1, http.requests.size)
    }
}
