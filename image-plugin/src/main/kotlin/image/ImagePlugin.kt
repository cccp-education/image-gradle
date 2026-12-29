package image

import image.provider.DEFAULT_IMAGE_PROVIDER_ORDER
import image.provider.DeriveImageTask
import image.provider.GenerateImageTask
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.tasks.TaskProvider
import java.io.File

private const val DEFAULT_DAILY_BUDGET = 100
private const val DEFAULT_OUTPUT_DIR = "build/images"
private const val HASH_LENGTH = 12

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
        configureDefaults(extension)
        val generateTask = registerGenerateTask(project, extension)
        registerDeriveTask(project, generateTask)
    }

    private fun configureDefaults(extension: ImageExtension) {
        extension.outputDir.convention(DEFAULT_OUTPUT_DIR)
        extension.prompt.convention("")
        extension.purpose.convention("ARTICLE")
        extension.format.convention("PNG")
        extension.provider.convention("auto")
        extension.providerOrder.convention(DEFAULT_IMAGE_PROVIDER_ORDER)
        extension.dailyImageBudget.convention(DEFAULT_DAILY_BUDGET)
    }

    private fun registerGenerateTask(
        project: Project,
        extension: ImageExtension,
    ): TaskProvider<GenerateImageTask> {
        val props = project.providers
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
        val budgetProvider =
            props
                .gradleProperty("image.dailyBudget")
                .map { it.toInt() }
                .orElse(extension.dailyImageBudget)
        val outputFileProvider =
            project.layout
                .file(props.gradleProperty("image.output").map { project.file(it) })
                .orElse(
                    project.layout.file(
                        project.providers.provider {
                            val dir =
                                project.file(
                                    props.gradleProperty("image.outputDir").orElse(extension.outputDir).get(),
                                )
                            val format = formatProvider.get()
                            val parts =
                                listOf(
                                    promptProvider.orNull ?: "",
                                    purposeProvider.get(),
                                    format,
                                    seedProvider.orNull?.toString() ?: "",
                                    widthProvider.orNull?.toString() ?: "",
                                    heightProvider.orNull?.toString() ?: "",
                                )
                            val hash = ImageCacheKey.sha256(*parts.toTypedArray()).take(HASH_LENGTH)
                            val extensionName = ImageFormat.fromExtension(format)?.extension ?: format.lowercase()
                            File(dir, "image-$hash.$extensionName")
                        },
                    ),
                )
        return project.tasks.register("generateImage", GenerateImageTask::class.java) { task ->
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
    }

    private fun registerDeriveTask(
        project: Project,
        generateTask: TaskProvider<GenerateImageTask>,
    ) {
        val props = project.providers
        val derivePurpose = props.gradleProperty("image.derive.purpose").orElse("OG_CARD")
        val deriveFormat = props.gradleProperty("image.derive.format").orElse("PNG")
        val deriveOutputProvider =
            project.layout
                .file(props.gradleProperty("image.derive.output").map { project.file(it) })
                .orElse(
                    project.layout.file(
                        project.providers.provider {
                            val source =
                                generateTask
                                    .get()
                                    .output
                                    .get()
                                    .asFile
                            val purpose = derivePurpose.get()
                            val extensionName =
                                ImageFormat.fromExtension(deriveFormat.get())?.extension ?: "png"
                            val fileName = "${source.nameWithoutExtension}-${purpose.lowercase()}.$extensionName"
                            File(source.parentFile, fileName)
                        },
                    ),
                )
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
