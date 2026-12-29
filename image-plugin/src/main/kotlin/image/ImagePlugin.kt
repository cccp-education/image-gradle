package image

import image.bank.DEFAULT_IMAGE_BANK_ORDER
import image.bank.ImageBanksConfig
import image.bank.SourceImageTask
import image.provider.DEFAULT_IMAGE_PROVIDER_ORDER
import image.provider.DeriveImageTask
import image.provider.GenerateImageTask
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.file.RegularFile
import org.gradle.api.provider.Provider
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
public class ImagePlugin : Plugin<Project> {
    override fun apply(project: Project) {
        val extension = project.extensions.create("image", ImageExtension::class.java)
        configureDefaults(extension)
        val generateTask = registerGenerateTask(project, extension)
        registerDeriveTask(project, generateTask)
        registerSourceTask(project, extension)
    }

    private fun configureDefaults(extension: ImageExtension) {
        extension.outputDir.convention(DEFAULT_OUTPUT_DIR)
        extension.prompt.convention("")
        extension.purpose.convention("ARTICLE")
        extension.format.convention("PNG")
        extension.provider.convention("auto")
        extension.providerOrder.convention(DEFAULT_IMAGE_PROVIDER_ORDER)
        extension.dailyImageBudget.convention(DEFAULT_DAILY_BUDGET)
        extension.sourceQuery.convention("")
        extension.sourcePurpose.convention("OG_CARD")
        extension.sourceBank.convention("auto")
        extension.sourceBankOrder.convention(DEFAULT_IMAGE_BANK_ORDER)
        val bankDefaults = ImageBanksConfig()
        extension.sourceUnsplashUtmSource.convention(bankDefaults.unsplashUtmSource)
        extension.sourceUnsplashOrderBy.convention(bankDefaults.unsplashOrderBy)
        extension.sourceUnsplashContentFilter.convention(bankDefaults.unsplashContentFilter)
        extension.sourceUnsplashLang.convention(bankDefaults.unsplashLang)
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
        val outputFileProvider = generateOutputProvider(project, extension)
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

    private fun generateOutputProvider(
        project: Project,
        extension: ImageExtension,
    ): Provider<RegularFile> {
        val props = project.providers
        val projectDir = project.layout.projectDirectory.asFile
        val prompt = props.gradleProperty("image.prompt").orElse(extension.prompt)
        val purpose = props.gradleProperty("image.purpose").orElse(extension.purpose)
        val format = props.gradleProperty("image.format").orElse(extension.format)
        val seed = props.gradleProperty("image.seed").map { it.toLong() }.orElse(extension.seed)
        val width = props.gradleProperty("image.width").map { it.toInt() }.orElse(extension.width)
        val height = props.gradleProperty("image.height").map { it.toInt() }.orElse(extension.height)
        val outputDir = props.gradleProperty("image.outputDir").orElse(extension.outputDir)
        val defaultOutput =
            project.layout.file(
                project.providers.provider {
                    val dir = resolvePath(projectDir, outputDir.get())
                    val imageFormat = format.get()
                    val parts =
                        listOf(
                            prompt.orNull ?: "",
                            purpose.get(),
                            imageFormat,
                            seed.orNull?.toString() ?: "",
                            width.orNull?.toString() ?: "",
                            height.orNull?.toString() ?: "",
                        )
                    val hash = ImageCacheKey.sha256(*parts.toTypedArray()).take(HASH_LENGTH)
                    val extensionName = ImageFormat.fromExtension(imageFormat)?.extension ?: imageFormat.lowercase()
                    File(dir, "image-$hash.$extensionName")
                },
            )
        val requested =
            project.layout.file(
                props.gradleProperty("image.output").map { path -> resolvePath(projectDir, path) },
            )
        return requested.orElse(defaultOutput)
    }

    private fun registerDeriveTask(
        project: Project,
        generateTask: TaskProvider<GenerateImageTask>,
    ) {
        val props = project.providers
        val projectDir = project.layout.projectDirectory.asFile
        val derivePurpose = props.gradleProperty("image.derive.purpose").orElse("OG_CARD")
        val deriveFormat = props.gradleProperty("image.derive.format").orElse("PNG")
        val derivedBase =
            generateTask
                .flatMap { it.output }
                .zip(derivePurpose) { source, purpose ->
                    val file = source.asFile
                    file.parentFile to "${file.nameWithoutExtension}-${purpose.lowercase()}"
                }
        val defaultDeriveOutput =
            project.layout.file(
                derivedBase.zip(deriveFormat) { (parent, base), format ->
                    val extensionName = ImageFormat.fromExtension(format)?.extension ?: "png"
                    File(parent, "$base.$extensionName")
                },
            )
        val requested =
            project.layout.file(
                props.gradleProperty("image.derive.output").map { path -> resolvePath(projectDir, path) },
            )
        val deriveOutputProvider = requested.orElse(defaultDeriveOutput)
        project.tasks.register("deriveImage", DeriveImageTask::class.java) { task ->
            task.group = "image"
            task.description = "Derives an Open Graph card or thumbnail from the generated image"
            task.source.set(generateTask.flatMap { it.output })
            task.purpose.set(derivePurpose)
            task.format.set(deriveFormat)
            task.output.set(deriveOutputProvider)
        }
    }

    private fun registerSourceTask(
        project: Project,
        extension: ImageExtension,
    ) {
        val props = project.providers
        val projectDir = project.layout.projectDirectory.asFile
        val query = props.gradleProperty("image.source.query").orElse(extension.sourceQuery)
        val purpose = props.gradleProperty("image.source.purpose").orElse(extension.sourcePurpose)
        val bank = props.gradleProperty("image.source.bank").orElse(extension.sourceBank)
        val order =
            props
                .gradleProperty("image.source.bankOrder")
                .map { raw -> raw.split(",").map { it.trim() }.filter { it.isNotEmpty() } }
                .orElse(extension.sourceBankOrder)
        val outputDir = props.gradleProperty("image.outputDir").orElse(extension.outputDir)
        val defaultOutput =
            project.layout.file(
                project.providers.provider {
                    val dir = resolvePath(projectDir, outputDir.get())
                    val hash = ImageCacheKey.sha256(query.orNull ?: "", purpose.get(), bank.get()).take(HASH_LENGTH)
                    File(dir, "source-$hash.png")
                },
            )
        val requested =
            project.layout.file(
                props.gradleProperty("image.source.output").map { path -> resolvePath(projectDir, path) },
            )
        val outputProvider = requested.orElse(defaultOutput)
        val unsplashUtmSource =
            props.gradleProperty("image.source.unsplash.utmSource").orElse(extension.sourceUnsplashUtmSource)
        val unsplashOrderBy =
            props.gradleProperty("image.source.unsplash.orderBy").orElse(extension.sourceUnsplashOrderBy)
        val unsplashContentFilter =
            props.gradleProperty("image.source.unsplash.contentFilter").orElse(extension.sourceUnsplashContentFilter)
        val unsplashLang =
            props.gradleProperty("image.source.unsplash.lang").orElse(extension.sourceUnsplashLang)
        project.tasks.register("sourceImage", SourceImageTask::class.java) { task ->
            task.group = "image"
            task.description = "Sources an existing Creative Commons / royalty-free image from an image bank"
            task.query.set(query)
            task.purpose.set(purpose)
            task.bankName.set(bank)
            task.bankOrder.set(order)
            task.unsplashUtmSource.set(unsplashUtmSource)
            task.unsplashOrderBy.set(unsplashOrderBy)
            task.unsplashContentFilter.set(unsplashContentFilter)
            task.unsplashLang.set(unsplashLang)
            task.output.set(outputProvider)
        }
    }

    private fun resolvePath(
        projectDir: File,
        path: String,
    ): File {
        val file = File(path)
        return if (file.isAbsolute) file else File(projectDir, path)
    }
}
