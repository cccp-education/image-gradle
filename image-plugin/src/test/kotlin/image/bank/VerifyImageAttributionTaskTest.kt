package image.bank

import image.ImagePlugin
import org.gradle.api.GradleException
import org.gradle.api.Project
import org.gradle.testfixtures.ProjectBuilder
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class VerifyImageAttributionTaskTest {
    @TempDir
    lateinit var tempDir: File

    private fun project(): Project = ProjectBuilder.builder().build().also { it.plugins.apply(ImagePlugin::class.java) }

    private fun attribution(
        author: String = "Alice",
        license: ImageLicense = ImageLicense.CC_BY,
    ): ImageAttribution =
        ImageAttribution(
            bank = "openverse",
            candidateId = "1",
            title = "Forest",
            author = author,
            license = license,
            licenseUrl = "https://cc/by",
            sourcePageUrl = "https://page/1",
            downloadUrl = "https://img/1.png",
        )

    private fun taskWithDir(): VerifyImageAttributionTask {
        val project = project()
        val task = project.tasks.getByName("verifyImageAttribution") as VerifyImageAttributionTask
        task.imagesDir.set(project.layout.dir(project.providers.provider { tempDir }))
        return task
    }

    @Test
    fun `plugin registers verifyImageAttribution`() {
        assertNotNull(project().tasks.findByName("verifyImageAttribution"))
    }

    @Test
    fun `sidecar serializes and parses round trip`() {
        val original = attribution()
        val parsed = AttributionSidecar.parse(AttributionSidecar.serialize(original))
        assertEquals(original, parsed)
        assertNull(AttributionSidecar.parse("not-json"))
    }

    @Test
    fun `a valid sidecar and its image pass the audit`() {
        File(tempDir, "source-1.png").writeBytes(byteArrayOf(1))
        File(tempDir, "source-1.attribution.json").writeText(AttributionSidecar.serialize(attribution()))

        taskWithDir().verify()
    }

    @Test
    fun `an attribution license without author fails the audit`() {
        File(tempDir, "source-1.png").writeBytes(byteArrayOf(1))
        File(tempDir, "source-1.attribution.json")
            .writeText(AttributionSidecar.serialize(attribution(author = " ")))

        val error = assertFailsWith<GradleException> { taskWithDir().verify() }

        assertTrue(error.message!!.contains("missing author"))
    }

    @Test
    fun `an orphan sidecar fails the audit`() {
        File(tempDir, "source-1.attribution.json").writeText(AttributionSidecar.serialize(attribution()))

        val error = assertFailsWith<GradleException> { taskWithDir().verify() }

        assertTrue(error.message!!.contains("missing image"))
    }

    @Test
    fun `invalid JSON fails the audit`() {
        File(tempDir, "source-1.png").writeBytes(byteArrayOf(1))
        File(tempDir, "source-1.attribution.json").writeText("garbage")

        val error = assertFailsWith<GradleException> { taskWithDir().verify() }

        assertTrue(error.message!!.contains("invalid JSON"))
    }
}
