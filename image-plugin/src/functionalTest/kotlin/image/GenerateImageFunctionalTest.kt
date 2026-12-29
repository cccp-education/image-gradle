package image

import org.gradle.testkit.runner.GradleRunner
import org.gradle.testkit.runner.TaskOutcome
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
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
