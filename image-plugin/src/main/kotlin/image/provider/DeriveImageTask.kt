package image.provider

import image.ImageFormat
import image.ImagePurpose
import image.ImageRasterDeriver
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.CacheableTask
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction

@CacheableTask
public abstract class DeriveImageTask : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.RELATIVE)
    public abstract val source: RegularFileProperty

    @get:Input
    public abstract val purpose: Property<String>

    @get:Input
    public abstract val format: Property<String>

    @get:OutputFile
    public abstract val output: RegularFileProperty

    @TaskAction
    public fun derive() {
        val imagePurpose = parsePurpose(purpose.get())
        val imageFormat = parseFormat(format.get())
        val sourceBytes = source.get().asFile.readBytes()
        val derived = ImageRasterDeriver.derive(sourceBytes, imagePurpose.defaultDimensions, imageFormat)
        val target = output.get().asFile
        target.parentFile?.mkdirs()
        target.writeBytes(derived)
        val dimensions = imagePurpose.defaultDimensions
        logger.lifecycle(
            "Derived image ${imagePurpose.name} (${dimensions.width}x${dimensions.height}): ${target.path}",
        )
    }

    private fun parsePurpose(raw: String): ImagePurpose =
        ImagePurpose.entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) }
            ?: throw GradleException(
                "unknown image purpose '$raw' (expected one of ${ImagePurpose.entries.joinToString()})",
            )

    private fun parseFormat(raw: String): ImageFormat {
        val value = raw.trim()
        return ImageFormat.entries.firstOrNull {
            it.name.equals(value, ignoreCase = true) ||
                it.extension.equals(value.removePrefix("."), ignoreCase = true)
        } ?: throw GradleException(
            "unknown image format '$raw' (expected one of ${ImageFormat.entries.joinToString()})",
        )
    }
}
