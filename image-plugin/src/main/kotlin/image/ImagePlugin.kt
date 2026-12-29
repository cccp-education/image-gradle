package image

import image.provider.DEFAULT_IMAGE_PROVIDER_ORDER
import image.provider.DeriveImageTask
import image.provider.GenerateImageTask
import org.gradle.api.Plugin
import org.gradle.api.Project
import java.io.File

/**
 * Image Gradle Plugin — image generation and derivatives behind a provider pool.
 *
 * Registers:
 *  - `generateImage` — prompt -> image through the free-first provider pool;
 *  - `deriveImage` — non-destructive derivative (OG card, thumbnail) of the
 *    generated asset.
 */
class ImagePlugin : Plugin<Project> {
    override fun apply(project: Project) {
        val extension = project.extensions.create("image", ImageExtension::class.java)
        extension.outputDir.convention("build/images")
        extension.prompt.convention("")
        extension.purpose.convention("ARTICLE")
        extension.format.convention("PNG")
        extension.provider.convention("auto")
        extension.providerOrder.convention(DEFAULT_IMAGE_PROVIDER_ORDER)
        extension.dailyImageBudget.convention(100)

        val props = project.providers
        val outputDirProvider = props.gradleProperty("image.outputDir").orElse(extension.outputDir)
        val promptProvider = props.gradleProperty("image.prompt").orElse(extension.prompt)
        val purposeProvider = props.gradleProperty("image.purpose").orElse(extension.purpose)
        val formatProvider = props.gradleProperty("image.format").orElse(extension.format)
        val providerProvider = props.gradleProperty("image.provider").orElse(extension.provider)
        val orderProvider =
            props
                .gradleProperty("image.providerOrder")
                .map { raw -> raw.split(",").map { it.trim() }.filter { it.isNotEmpty() } }
                .orElse(extension.providerOrder)
        val widthProvider = props.gradleProperty("image.width").map { it.toInt() }.orElse(extension.width)
        val heightProvider = props.gradleProperty("image.height").map { it.toInt() }.orElse(extension.height)
        val seedProvider = props.gradleProperty("image.seed").map { it.toLong() }.orElse(extension.seed)
        val budgetProvider = props.gradleProperty("image.dailyBudget").map { it.toInt() }.orElse(extension.dailyImageBudget)

        val defaultOutput =
            project.layout.file(
                project.providers.provider {
                    val dir = project.file(outputDirProvider.get())
                    val purpose = purposeProvider.get()
                    val format = formatProvider.get()
                    val prompt = promptProvider.orNull ?: ""
                    val seedValue = seedProvider.orNull?.toString() ?: ""
                    val widthValue = widthProvider.orNull?.toString() ?: ""
                    val heightValue = heightProvider.orNull?.toString() ?: ""
                    val hash = ImageCacheKey.sha256(prompt, purpose, format, seedValue, widthValue, heightValue).take(12)
                    val fileExtension = ImageFormat.fromExtension(format)?.extension ?: format.lowercase()
                    File(dir, "image-$hash.$fileExtension")
                },
            )
        val outputFileProvider =
            project.layout
                .file(props.gradleProperty("image.output").map { project.file(it) })
                .orElse(defaultOutput)

        val generateTask =
            project.tasks.register("generateImage", GenerateImageTask::class.java) { task ->
                task.group = "image"
                task.description = "Generates one image from a prompt behind the provider pool"
                task.prompt.set(promptProvider)
                task.purpose.set(purposeProvider)
                task.format.set(formatProvider)
                task.providerName.set(providerProvider)
                task.providerOrder.set(orderProvider)
                task.width.set(widthProvider)
                task.height.set(heightProvider)
                task.seed.set(seedProvider)
                task.dailyImageBudget.set(budgetProvider)
                task.output.set(outputFileProvider)
            }

        val derivePurpose = props.gradleProperty("image.derive.purpose").orElse("OG_CARD")
        val deriveFormat = props.gradleProperty("image.derive.format").orElse("PNG")
        val defaultDeriveOutput =
            project.layout.file(
                project.providers.provider {
                    val source =
                        generateTask
                            .get()
                            .output
                            .get()
                            .asFile
                    val purpose = derivePurpose.get()
                    val fileExtension = ImageFormat.fromExtension(deriveFormat.get())?.extension ?: "png"
                    File(source.parentFile, "${source.nameWithoutExtension}-${purpose.lowercase()}.$fileExtension")
                },
            )
        val deriveOutputProvider =
            project.layout
                .file(props.gradleProperty("image.derive.output").map { project.file(it) })
                .orElse(defaultDeriveOutput)

        project.tasks.register("deriveImage", DeriveImageTask::class.java) { task ->
            task.group = "image"
            task.description = "Derives an Open Graph card or thumbnail from the generated image"
            task.source.set(generateTask.flatMap { it.output })
            task.purpose.set(derivePurpose)
            task.format.set(deriveFormat)
            task.output.set(deriveOutputProvider)
        }
    }
}
