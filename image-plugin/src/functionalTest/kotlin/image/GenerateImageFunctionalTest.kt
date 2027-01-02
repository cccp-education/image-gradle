package image

import com.sun.net.httpserver.HttpServer
import org.gradle.testkit.runner.GradleRunner
import org.gradle.testkit.runner.TaskOutcome
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.InetSocketAddress
import javax.imageio.ImageIO
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class GenerateImageFunctionalTest {
    @TempDir
    lateinit var projectDir: File

    private fun writeBuild(content: String) {
        File(projectDir, "settings.gradle.kts").writeText("rootProject.name = \"image-ft\"\n")
        File(projectDir, "build.gradle.kts").writeText(content)
    }

    private fun runner(vararg args: String): GradleRunner =
        GradleRunner
            .create()
            .withProjectDir(projectDir)
            .withPluginClasspath()
            .withArguments(*args)

    @Test
    fun `tasks lists generateImage and deriveImage`() {
        writeBuild("plugins { id(\"education.cccp.image\") }\n")

        val result = runner("tasks", "--all").build()

        assertEquals(TaskOutcome.SUCCESS, result.task(":tasks")?.outcome)
        assertTrue(result.output.contains("generateImage"))
        assertTrue(result.output.contains("deriveImage"))
    }

    @Test
    fun `generateImage fails actionably when the prompt is blank`() {
        writeBuild("plugins { id(\"education.cccp.image\") }\n")

        val result = runner("generateImage").buildAndFail()

        assertTrue(result.output.contains("prompt must not be blank"))
    }

    @Test
    fun `generateImage calls the configured provider base url and writes provenance`() {
        val png =
            ByteArrayOutputStream()
                .also { ImageIO.write(BufferedImage(64, 64, BufferedImage.TYPE_INT_RGB), "png", it) }
                .toByteArray()
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/") { exchange ->
            exchange.responseHeaders.add("Content-Type", "image/png")
            exchange.sendResponseHeaders(200, png.size.toLong())
            exchange.responseBody.use { it.write(png) }
        }
        server.start()
        try {
            val port = server.address.port
            writeBuild(
                """
                plugins { id("education.cccp.image") }
                image {
                    prompt.set("a red fox")
                    provider.set("pollinations")
                    providerBaseUrls.set(mapOf("pollinations" to "http://127.0.0.1:$port"))
                }
                """.trimIndent() + "\n",
            )

            val result = runner("generateImage").build()

            assertEquals(TaskOutcome.SUCCESS, result.task(":generateImage")?.outcome)
            val images = File(projectDir, "build/images").listFiles().orEmpty()
            assertTrue(images.any { it.name.startsWith("image-") && it.name.endsWith(".png") })
            assertTrue(images.any { it.name.endsWith(".provenance.json") })
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun `generateImage fails when the explicit provider has no credentials`() {
        writeBuild(
            """
            plugins { id("education.cccp.image") }
            image {
                prompt.set("a red fox")
                provider.set("fal")
            }
            """.trimIndent() + "\n",
        )

        val result = runner("generateImage").buildAndFail()

        assertTrue(result.output.contains("no image provider configured"))
    }
}
