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

class SourceImageFunctionalTest {
    @TempDir
    lateinit var projectDir: File

    private fun writeBuild(content: String) {
        File(projectDir, "settings.gradle.kts").writeText("rootProject.name = \"image-source-ft\"\n")
        File(projectDir, "build.gradle.kts").writeText(content)
    }

    @Test
    fun `sourceImage downloads from a configured bank base url and writes attribution`() {
        val png =
            ByteArrayOutputStream()
                .also { ImageIO.write(BufferedImage(100, 100, BufferedImage.TYPE_INT_RGB), "png", it) }
                .toByteArray()
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        val port = server.address.port
        val json =
            """
            {"results":[{"id":"1","title":"Forest","creator":"Alice",
              "url":"http://127.0.0.1:$port/image.png",
              "foreign_landing_url":"https://page/1","width":100,"height":100,
              "license":"by","license_url":"https://cc/by"}]}
            """.trimIndent()
        server.createContext("/") { exchange ->
            if (exchange.requestURI.path.startsWith("/v1/images")) {
                val body = json.toByteArray(Charsets.UTF_8)
                exchange.responseHeaders.add("Content-Type", "application/json")
                exchange.sendResponseHeaders(200, body.size.toLong())
                exchange.responseBody.use { it.write(body) }
            } else {
                exchange.responseHeaders.add("Content-Type", "image/png")
                exchange.sendResponseHeaders(200, png.size.toLong())
                exchange.responseBody.use { it.write(png) }
            }
        }
        server.start()
        try {
            writeBuild(
                """
                plugins { id("education.cccp.image") }
                image {
                    sourceQuery.set("forest")
                    sourceBank.set("openverse")
                    bankBaseUrls.set(mapOf("openverse" to "http://127.0.0.1:$port"))
                }
                """.trimIndent() + "\n",
            )

            val result =
                GradleRunner
                    .create()
                    .withProjectDir(projectDir)
                    .withPluginClasspath()
                    .withArguments("sourceImage")
                    .build()

            assertEquals(TaskOutcome.SUCCESS, result.task(":sourceImage")?.outcome)
            val images = File(projectDir, "build/images").listFiles().orEmpty()
            assertTrue(images.any { it.name.startsWith("source-") && it.name.endsWith(".png") })
            assertTrue(images.any { it.name.endsWith(".attribution.json") })
        } finally {
            server.stop(0)
        }
    }
}
