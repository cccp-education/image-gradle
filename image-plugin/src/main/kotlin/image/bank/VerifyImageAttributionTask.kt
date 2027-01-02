package image.bank

import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.TaskAction
import org.gradle.work.DisableCachingByDefault
import java.io.File

/** Audits sourced-image attribution sidecars for compliance. */
@DisableCachingByDefault(because = "Static audit of attribution sidecars")
public abstract class VerifyImageAttributionTask : DefaultTask() {
    @get:Internal
    public abstract val imagesDir: DirectoryProperty

    @TaskAction
    public fun verify() {
        val root = imagesDir.get().asFile
        if (!root.isDirectory) {
            logger.lifecycle("Image attribution audit skipped (no directory): ${root.path}")
            return
        }
        val findings = mutableListOf<String>()
        val sidecars =
            root
                .walkTopDown()
                .filter { it.isFile && it.name.endsWith(".attribution.json") }
                .sortedBy { it.path }
                .toList()
        for (sidecar in sidecars) {
            val issues = AttributionSidecar.validate(sidecar.readText()).toMutableList()
            val base = sidecar.name.removeSuffix(".attribution.json")
            val hasImage = IMAGE_EXTENSIONS.any { File(sidecar.parentFile, "$base.$it").isFile }
            if (!hasImage) issues += "missing image"
            if (issues.isNotEmpty()) {
                findings += "${sidecar.relativeTo(root).path}: ${issues.joinToString(", ")}"
            }
        }
        if (findings.isNotEmpty()) {
            throw GradleException("image attribution audit failed:\n${findings.joinToString("\n")}")
        }
        logger.lifecycle("Image attribution audit OK (${sidecars.size} sidecar(s))")
    }

    private companion object {
        val IMAGE_EXTENSIONS = listOf("png", "jpg", "jpeg")
    }
}
