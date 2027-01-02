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
        assertEquals("cccp-education", extension.sourceUnsplashUtmSource.get())
        assertEquals("relevant", extension.sourceUnsplashOrderBy.get())
        assertEquals("high", extension.sourceUnsplashContentFilter.get())
        assertEquals("en", extension.sourceUnsplashLang.get())
        assertEquals(1, extension.sourcePage.get())
        assertEquals("", extension.sourceLanguage.get())
        assertEquals(0, extension.sourceMinWidth.get())
        assertEquals(0, extension.sourceMinHeight.get())
    }

    @Test
    fun `sourceImage passes unsplash config and enriches the attribution sidecar`() {
        val project = project()
        val extension = project.extensions.getByType(ImageExtension::class.java)
        extension.sourceQuery.set("forest")
        extension.sourceBank.set("unsplash")
        extension.sourceUnsplashOrderBy.set("latest")
        val task = project.tasks.getByName("sourceImage") as SourceImageTask
        val output = File(project.projectDir, "build/images/unsplash.png")
        task.output.set(output)
        val http = FakeImageHttp()
        http.enqueue(
            jsonResponse(
                """
                {"results":[{"id":"u1","description":"Trees","width":100,"height":100,
                  "urls":{"raw":"https://images.unsplash.com/photo-1?ixid=abc"},
                  "user":{"name":"Carol","links":{"html":"https://unsplash.com/@carol"}},
                  "links":{"html":"https://unsplash.com/photos/u1",
                    "download_location":"https://api.unsplash.com/photos/u1/download?ixid=abc"}}]}
                """.trimIndent(),
            ),
        )
        http.enqueue(jsonResponse("""{"url":"https://images.unsplash.com/photo-1"}"""))
        http.enqueue(imageResponse(pngBytes(100, 100), "image/png"))
        task.http = http
        task.env = { key -> if (key == "UNSPLASH_ACCESS_KEY") "uk" else null }

        task.source()

        assertTrue(output.exists())
        val image = ImageIO.read(ByteArrayInputStream(output.readBytes()))
        assertNotNull(image)
        assertEquals(1200, image.width)
        assertEquals(630, image.height)
        val sidecar = File(output.parentFile, "unsplash.attribution.json")
        assertTrue(sidecar.exists())
        val json = sidecar.readText()
        assertTrue(json.contains("unsplash"))
        assertTrue(json.contains("Carol"))
        assertTrue(json.contains("https://unsplash.com/@carol"))
        assertTrue(json.contains("utm_source=cccp-education"))
        val searchUrl = http.requests.first().url
        assertTrue(searchUrl.contains("orientation=landscape"))
        assertTrue(searchUrl.contains("content_filter=high"))
        assertTrue(searchUrl.contains("order_by=latest"))
        assertTrue(searchUrl.contains("lang=en"))
        assertEquals(3, http.requests.size)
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
    fun `sourceImage forwards page language and minimum resolution`() {
        val project = project()
        val extension = project.extensions.getByType(ImageExtension::class.java)
        extension.sourceQuery.set("forest")
        extension.sourceBank.set("openverse")
        extension.sourcePage.set(2)
        extension.sourceLanguage.set("fr")
        extension.sourceMinWidth.set(800)
        extension.sourceMinHeight.set(600)
        val task = project.tasks.getByName("sourceImage") as SourceImageTask
        val output = File(project.projectDir, "build/images/paged.png")
        task.output.set(output)
        val http = FakeImageHttp()
        http.enqueue(
            jsonResponse(
                """
                {"results":[
                  {"id":"small","title":"Small forest","creator":"Alice","url":"https://img/small.png",
                   "foreign_landing_url":"https://page/small","width":640,"height":480,
                   "license":"cc0","license_url":"https://cc/cc0"},
                  {"id":"large","title":"Large forest","creator":"Bob","url":"https://img/large.png",
                   "foreign_landing_url":"https://page/large","width":1200,"height":630,
                   "license":"by","license_url":"https://cc/by"}
                ]}
                """.trimIndent(),
            ),
        )
        http.enqueue(imageResponse(pngBytes(1200, 630), "image/png"))
        task.http = http
        task.env = { null }

        task.source()

        assertTrue(output.exists())
        val searchUrl = http.requests.first().url
        assertTrue(searchUrl.contains("page=2"))
        assertTrue(searchUrl.contains("language=fr"))
        assertEquals(2, http.requests.size)
        val sidecar = File(output.parentFile, "paged.attribution.json")
        assertTrue(sidecar.readText().contains("Large forest"))
    }

    @Test
    fun `sourceImage resolves the configured bank environment variable name`() {
        val project = project()
        val extension = project.extensions.getByType(ImageExtension::class.java)
        extension.sourceQuery.set("forest")
        extension.sourceBank.set("unsplash")
        extension.bankEnv.set(mapOf("unsplash" to "MY_UNSPLASH_KEY"))
        val task = project.tasks.getByName("sourceImage") as SourceImageTask
        val output = File(project.projectDir, "build/images/custom-env.png")
        task.output.set(output)
        val http = FakeImageHttp()
        http.enqueue(
            jsonResponse(
                """
                {"results":[{"id":"u1","description":"Trees","width":100,"height":100,
                  "urls":{"raw":"https://images.unsplash.com/photo-1?ixid=abc"},
                  "user":{"name":"Carol","links":{"html":"https://unsplash.com/@carol"}},
                  "links":{"html":"https://unsplash.com/photos/u1",
                    "download_location":"https://api.unsplash.com/photos/u1/download?ixid=abc"}}]}
                """.trimIndent(),
            ),
        )
        http.enqueue(jsonResponse("""{"url":"https://images.unsplash.com/photo-1"}"""))
        http.enqueue(imageResponse(pngBytes(100, 100), "image/png"))
        task.http = http
        task.env = { key -> if (key == "MY_UNSPLASH_KEY") "custom-key" else null }

        task.source()

        assertTrue(output.exists())
        assertEquals(3, http.requests.size)
        assertEquals("Client-ID custom-key", http.requests.first().headers["Authorization"])
    }

    @Test
    fun `an invalid page fails actionably`() {
        val project = project()
        val extension = project.extensions.getByType(ImageExtension::class.java)
        extension.sourceQuery.set("forest")
        extension.sourcePage.set(0)
        val task = project.tasks.getByName("sourceImage") as SourceImageTask
        task.output.set(File(project.projectDir, "build/images/invalid-page.png"))
        task.http = FakeImageHttp()
        task.env = { null }

        val error = assertFailsWith<GradleException> { task.source() }

        assertTrue(error.message!!.contains("page must be positive"))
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
