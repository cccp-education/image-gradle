package image

import image.bank.DEFAULT_IMAGE_BANK_ORDER
import image.bank.ImageBanksConfig
import image.bank.SourceImageTask
import image.bank.VerifyImageAttributionTask
import image.provider.DEFAULT_IMAGE_PROVIDER_ORDER
import image.provider.DeriveImageTask
import image.provider.GenerateImageTask
import image.provider.GenerateImagesTask
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.file.RegularFile
import org.gradle.api.provider.Provider
import org.gradle.api.provider.ProviderFactory
import org.gradle.api.tasks.TaskProvider
import java.io.File

private const val DEFAULT_DAILY_BUDGET = 100
private const val DEFAULT_OUTPUT_DIR = "build/images"
private const val HASH_LENGTH = 12
private const val DEFAULT_HTTP_TIMEOUT_SECONDS = 60
private const val DEFAULT_RETRY_MAX_ATTEMPTS = 3
private const val DEFAULT_RETRY_BASE_DELAY_MILLIS = 500L

private data class SourceOutputs(
    val output: Provider<RegularFile>,
    val requestedAttributionPath: Provider<String>,
)

private data class SourceOptions(
    val commercialUse: Provider<Boolean>,
    val attributionAllowed: Provider<Boolean>,
    val attributionRequired: Provider<Boolean>,
    val allowNoDerivatives: Provider<Boolean>,
    val timeoutSeconds: Provider<Int>,
    val retryMaxAttempts: Provider<Int>,
    val retryBaseDelayMillis: Provider<Long>,
)

private data class SourceSearchInputs(
    val query: Provider<String>,
    val purpose: Provider<String>,
    val bank: Provider<String>,
    val order: Provider<List<String>>,
    val page: Provider<Int>,
    val language: Provider<String>,
    val minWidth: Provider<Int>,
    val minHeight: Provider<Int>,
)

private data class ProviderScalarInputs(
    val purpose: Provider<String>,
    val format: Provider<String>,
    val providerName: Provider<String>,
    val providerOrder: Provider<List<String>>,
    val allowPaid: Provider<Boolean>,
    val timeoutSeconds: Provider<Int>,
    val dailyBudget: Provider<Int>,
)

private fun boolOption(
    props: ProviderFactory,
    name: String,
    fallback: Provider<Boolean>,
): Provider<Boolean> = props.gradleProperty(name).map { it.toBoolean() }.orElse(fallback)

private fun prefixedMap(
    props: ProviderFactory,
    prefix: String,
    fallback: Provider<Map<String, String>>,
): Provider<Map<String, String>> =
    fallback.zip(props.gradlePropertiesPrefixedBy(prefix)) { configured, cli ->
        configured + cli.mapKeys { (key, _) -> key.removePrefix(prefix) }
    }

private fun intOption(
    props: ProviderFactory,
    name: String,
    fallback: Provider<Int>,
): Provider<Int> = props.gradleProperty(name).map { it.toInt() }.orElse(fallback)

private fun resolvePath(
    projectDir: File,
    path: String,
): File {
    val file = File(path)
    return if (file.isAbsolute) file else File(projectDir, path)
}

private fun providerScalarInputs(
    project: Project,
    extension: ImageExtension,
): ProviderScalarInputs {
    val props = project.providers
    return ProviderScalarInputs(
        purpose = props.gradleProperty("image.purpose").orElse(extension.purpose),
        format = props.gradleProperty("image.format").orElse(extension.format),
        providerName = props.gradleProperty("image.provider").orElse(extension.provider),
        providerOrder =
            props
                .gradleProperty("image.providerOrder")
                .map { raw -> raw.split(",").map { it.trim() }.filter { it.isNotEmpty() } }
                .orElse(extension.providerOrder),
        allowPaid = boolOption(props, "image.allowPaid", extension.allowPaid),
        timeoutSeconds =
            props.gradleProperty("image.httpTimeoutSeconds").map { it.toInt() }.orElse(extension.httpTimeoutSeconds),
        dailyBudget =
            props.gradleProperty("image.dailyBudget").map { it.toInt() }.orElse(extension.dailyImageBudget),
    )
}

private fun budgetFileProvider(
    project: Project,
    extension: ImageExtension,
    defaultBudget: Provider<RegularFile>,
): Provider<RegularFile> {
    val props = project.providers
    val projectDir = project.layout.projectDirectory.asFile
    val requestedBudget =
        project.layout.file(
            props
                .gradleProperty("image.budgetFile")
                .orElse(extension.budgetFile)
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .map { path -> resolvePath(projectDir, path) },
        )
    return requestedBudget.orElse(defaultBudget)
}

private fun sourceSearchInputs(
    project: Project,
    extension: ImageExtension,
): SourceSearchInputs {
    val props = project.providers
    return SourceSearchInputs(
        query = props.gradleProperty("image.source.query").orElse(extension.sourceQuery),
        purpose = props.gradleProperty("image.source.purpose").orElse(extension.sourcePurpose),
        bank = props.gradleProperty("image.source.bank").orElse(extension.sourceBank),
        order =
            props
                .gradleProperty("image.source.bankOrder")
                .map { raw -> raw.split(",").map { it.trim() }.filter { it.isNotEmpty() } }
                .orElse(extension.sourceBankOrder),
        page = intOption(props, "image.source.page", extension.sourcePage),
        language = props.gradleProperty("image.source.language").orElse(extension.sourceLanguage),
        minWidth = intOption(props, "image.source.minWidth", extension.sourceMinWidth),
        minHeight = intOption(props, "image.source.minHeight", extension.sourceMinHeight),
    )
}

private fun sourceOutputs(
    project: Project,
    extension: ImageExtension,
    search: SourceSearchInputs,
): SourceOutputs {
    val props = project.providers
    val projectDir = project.layout.projectDirectory.asFile
    val outputDir = props.gradleProperty("image.outputDir").orElse(extension.outputDir)
    val defaultOutput =
        project.layout.file(
            project.providers.provider {
                val dir = resolvePath(projectDir, outputDir.get())
                val hash =
                    ImageCacheKey
                        .sha256(
                            search.query.orNull ?: "",
                            search.purpose.get(),
                            search.bank.get(),
                            search.page.get().toString(),
                            search.language.orNull ?: "",
                            search.minWidth.get().toString(),
                            search.minHeight.get().toString(),
                        ).take(HASH_LENGTH)
                File(dir, "source-$hash.png")
            },
        )
    val requested =
        project.layout.file(
            props.gradleProperty("image.source.output").map { path -> resolvePath(projectDir, path) },
        )
    val outputProvider = requested.orElse(defaultOutput)
    return SourceOutputs(outputProvider, props.gradleProperty("image.source.attribution"))
}

private fun sourceOptions(
    project: Project,
    extension: ImageExtension,
): SourceOptions {
    val props = project.providers
    val timeout =
        props.gradleProperty("image.httpTimeoutSeconds").map { it.toInt() }.orElse(extension.httpTimeoutSeconds)
    return SourceOptions(
        commercialUse = boolOption(props, "image.source.license.commercialUse", extension.sourceCommercialUse),
        attributionAllowed =
            boolOption(props, "image.source.license.attributionAllowed", extension.sourceAttributionAllowed),
        attributionRequired =
            boolOption(props, "image.source.license.attributionRequired", extension.sourceAttributionRequired),
        allowNoDerivatives =
            boolOption(props, "image.source.license.allowNoDerivatives", extension.sourceAllowNoDerivatives),
        timeoutSeconds = timeout,
        retryMaxAttempts =
            props.gradleProperty("image.retryMaxAttempts").map { it.toInt() }.orElse(extension.retryMaxAttempts),
        retryBaseDelayMillis =
            props
                .gradleProperty("image.retryBaseDelayMillis")
                .map { it.toLong() }
                .orElse(extension.retryBaseDelayMillis),
    )
}

/**
 * Image Gradle Plugin — image generation and derivatives behind a provider pool.
 *
 * Registers:
 *  - `generateImage` — prompt -> image through the free-first provider pool;
 *  - `generateImages` — batch generation from a JSON plan with a manifest;
 *  - `deriveImage` — non-destructive derivative (OG card, thumbnail) of the
 *    generated asset;
 *  - `sourceImage` — free image sourcing with attribution sidecar;
 *  - `verifyImageAttribution` — attribution compliance audit.
 */
public class ImagePlugin : Plugin<Project> {
    override fun apply(project: Project) {
        val extension = project.extensions.create("image", ImageExtension::class.java)
        configureDefaults(extension)
        val generateTask = registerGenerateTask(project, extension)
        registerDeriveTask(project, generateTask)
        registerSourceTask(project, extension)
        registerVerifyTask(project, extension)
        registerBatchTask(project, extension)
    }

    private fun configureDefaults(extension: ImageExtension) {
        extension.outputDir.convention(DEFAULT_OUTPUT_DIR)
        extension.prompt.convention("")
        extension.purpose.convention("ARTICLE")
        extension.format.convention("PNG")
        extension.provider.convention("auto")
        extension.providerOrder.convention(DEFAULT_IMAGE_PROVIDER_ORDER)
        extension.dailyImageBudget.convention(DEFAULT_DAILY_BUDGET)
        extension.budgetFile.convention("")
        extension.planFile.convention("$DEFAULT_OUTPUT_DIR/plan.json")
        extension.planForce.convention(false)
        extension.providerModels.convention(emptyMap())
        extension.providerBaseUrls.convention(emptyMap())
        extension.providerEnv.convention(emptyMap())
        extension.bankBaseUrls.convention(emptyMap())
        extension.bankEnv.convention(emptyMap())
        extension.allowPaid.convention(false)
        extension.httpTimeoutSeconds.convention(DEFAULT_HTTP_TIMEOUT_SECONDS)
        extension.retryMaxAttempts.convention(DEFAULT_RETRY_MAX_ATTEMPTS)
        extension.retryBaseDelayMillis.convention(DEFAULT_RETRY_BASE_DELAY_MILLIS)
        extension.sourceCommercialUse.convention(true)
        extension.sourceAttributionAllowed.convention(true)
        extension.sourceAttributionRequired.convention(false)
        extension.sourceAllowNoDerivatives.convention(false)
        extension.sourceQuery.convention("")
        extension.sourcePurpose.convention("OG_CARD")
        extension.sourceBank.convention("auto")
        extension.sourceBankOrder.convention(DEFAULT_IMAGE_BANK_ORDER)
        extension.sourcePage.convention(1)
        extension.sourceLanguage.convention("")
        extension.sourceMinWidth.convention(0)
        extension.sourceMinHeight.convention(0)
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
        val inputs = providerScalarInputs(project, extension)
        val widthProvider = props.gradleProperty("image.width").map { it.toInt() }.orElse(extension.width)
        val heightProvider = props.gradleProperty("image.height").map { it.toInt() }.orElse(extension.height)
        val seedProvider = props.gradleProperty("image.seed").map { it.toLong() }.orElse(extension.seed)
        val promptProvider = props.gradleProperty("image.prompt").orElse(extension.prompt)
        val outputFileProvider = generateOutputProvider(project, extension)
        val provenanceProvider =
            project.layout.file(
                outputFileProvider.map { file ->
                    File(file.asFile.parentFile, "${file.asFile.nameWithoutExtension}.provenance.json")
                },
            )
        val defaultBudget =
            project.layout.file(
                outputFileProvider.map { file -> File(file.asFile.parentFile, "image-budget.json") },
            )
        return project.tasks.register("generateImage", GenerateImageTask::class.java) { task ->
            task.group = "image"
            task.description = "Generates one image from a prompt behind the provider pool"
            task.prompt.set(promptProvider)
            task.purpose.set(inputs.purpose)
            task.format.set(inputs.format)
            task.providerName.set(inputs.providerName)
            task.providerOrder.set(inputs.providerOrder)
            task.width.set(widthProvider)
            task.height.set(heightProvider)
            task.seed.set(seedProvider)
            task.dailyImageBudget.set(inputs.dailyBudget)
            task.providerModels.set(extension.providerModels)
            task.providerBaseUrls.set(extension.providerBaseUrls)
            task.providerEnv.set(prefixedMap(props, "image.provider.env.", extension.providerEnv))
            task.allowPaid.set(inputs.allowPaid)
            task.httpTimeoutSeconds.set(inputs.timeoutSeconds)
            task.output.set(outputFileProvider)
            task.provenanceFile.set(provenanceProvider)
            task.budgetFile.set(budgetFileProvider(project, extension, defaultBudget))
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
        val search = sourceSearchInputs(project, extension)
        val outputs = sourceOutputs(project, extension, search)
        val requestedAttribution =
            project.layout.file(
                outputs.requestedAttributionPath.map { path -> resolvePath(projectDir, path) },
            )
        val options = sourceOptions(project, extension)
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
            task.query.set(search.query)
            task.purpose.set(search.purpose)
            task.bankName.set(search.bank)
            task.bankOrder.set(search.order)
            task.page.set(search.page)
            task.language.set(search.language)
            task.minWidth.set(search.minWidth)
            task.minHeight.set(search.minHeight)
            task.unsplashUtmSource.set(unsplashUtmSource)
            task.unsplashOrderBy.set(unsplashOrderBy)
            task.unsplashContentFilter.set(unsplashContentFilter)
            task.unsplashLang.set(unsplashLang)
            task.bankBaseUrls.set(extension.bankBaseUrls)
            task.bankEnv.set(prefixedMap(props, "image.bank.env.", extension.bankEnv))
            task.licenseCommercialUse.set(options.commercialUse)
            task.licenseAttributionAllowed.set(options.attributionAllowed)
            task.licenseAttributionRequired.set(options.attributionRequired)
            task.licenseAllowNoDerivatives.set(options.allowNoDerivatives)
            task.httpTimeoutSeconds.set(options.timeoutSeconds)
            task.retryMaxAttempts.set(options.retryMaxAttempts)
            task.retryBaseDelayMillis.set(options.retryBaseDelayMillis)
            task.output.set(outputs.output)
            val defaultAttribution =
                project.layout.file(
                    task.output.map { file ->
                        File(file.asFile.parentFile, "${file.asFile.nameWithoutExtension}.attribution.json")
                    },
                )
            task.attributionFile.set(requestedAttribution.orElse(defaultAttribution))
        }
    }

    private fun registerVerifyTask(
        project: Project,
        extension: ImageExtension,
    ) {
        val props = project.providers
        val projectDir = project.layout.projectDirectory.asFile
        val verifyDir = props.gradleProperty("image.verify.dir").orElse(extension.outputDir)
        val dirProvider =
            project.layout.dir(
                project.providers.provider { resolvePath(projectDir, verifyDir.get()) },
            )
        project.tasks.register("verifyImageAttribution", VerifyImageAttributionTask::class.java) { task ->
            task.group = "verification"
            task.description = "Audits sourced-image attribution sidecars for compliance"
            task.imagesDir.set(dirProvider)
        }
    }

    private fun registerBatchTask(
        project: Project,
        extension: ImageExtension,
    ) {
        val props = project.providers
        val projectDir = project.layout.projectDirectory.asFile
        val inputs = providerScalarInputs(project, extension)
        val planFile =
            project.layout.file(
                props
                    .gradleProperty("image.plan.file")
                    .orElse(extension.planFile)
                    .map { path -> resolvePath(projectDir, path) },
            )
        val outputDirSetting = props.gradleProperty("image.outputDir").orElse(extension.outputDir)
        val outputDirProvider =
            project.layout.dir(project.providers.provider { resolvePath(projectDir, outputDirSetting.get()) })
        val manifestFile =
            project.layout.file(
                props
                    .gradleProperty("image.plan.manifest")
                    .map { path -> resolvePath(projectDir, path) }
                    .orElse(
                        project.providers.provider {
                            File(resolvePath(projectDir, outputDirSetting.get()), "manifest.json")
                        },
                    ),
            )
        val defaultBudget =
            project.layout.file(
                outputDirProvider.map { dir -> File(dir.asFile, "image-budget.json") },
            )
        val force = boolOption(props, "image.plan.force", extension.planForce)
        project.tasks.register("generateImages", GenerateImagesTask::class.java) { task ->
            task.group = "image"
            task.description = "Generates a batch of images from a JSON plan and writes a manifest"
            task.planFile.set(planFile)
            task.outputDir.set(outputDirProvider)
            task.manifestFile.set(manifestFile)
            task.purpose.set(inputs.purpose)
            task.format.set(inputs.format)
            task.providerName.set(inputs.providerName)
            task.providerOrder.set(inputs.providerOrder)
            task.providerModels.set(extension.providerModels)
            task.providerBaseUrls.set(extension.providerBaseUrls)
            task.providerEnv.set(prefixedMap(props, "image.provider.env.", extension.providerEnv))
            task.allowPaid.set(inputs.allowPaid)
            task.httpTimeoutSeconds.set(inputs.timeoutSeconds)
            task.dailyImageBudget.set(inputs.dailyBudget)
            task.force.set(force)
            task.budgetFile.set(budgetFileProvider(project, extension, defaultBudget))
        }
    }
}
