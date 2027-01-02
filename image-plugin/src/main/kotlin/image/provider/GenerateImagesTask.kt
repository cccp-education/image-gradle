package image.provider

import image.FileImageBudgetStore
import image.ImageBudget
import image.ImageDimensions
import image.ImageFormat
import image.ImageGenerationException
import image.ImageGenerator
import image.ImageNormalizer
import image.ImagePlan
import image.ImagePlanEntry
import image.ImageProvider
import image.ImagePurpose
import image.ImageRequest
import image.ImageSpecs
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.MapProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.Optional
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.work.DisableCachingByDefault
import java.io.File

private data class BatchEntryResult(
    val id: String,
    val output: String,
    val status: String,
    val provider: String,
    val model: String,
    val costTier: String,
)

/** Generates a batch of images from a JSON plan and writes a manifest. */
@DisableCachingByDefault(because = "Batch calls external image providers; outputs and manifest tracked")
public abstract class GenerateImagesTask : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.RELATIVE)
    public abstract val planFile: RegularFileProperty

    @get:OutputDirectory
    public abstract val outputDir: DirectoryProperty

    @get:OutputFile
    public abstract val manifestFile: RegularFileProperty

    @get:Input
    public abstract val purpose: Property<String>

    @get:Input
    public abstract val format: Property<String>

    @get:Input
    public abstract val providerName: Property<String>

    @get:Input
    public abstract val providerOrder: ListProperty<String>

    @get:Input
    public abstract val providerModels: MapProperty<String, String>

    @get:Input
    public abstract val providerBaseUrls: MapProperty<String, String>

    @get:Input
    public abstract val providerEnv: MapProperty<String, String>

    @get:Input
    public abstract val allowPaid: Property<Boolean>

    @get:Input
    public abstract val httpTimeoutSeconds: Property<Int>

    @get:Input
    public abstract val dailyImageBudget: Property<Int>

    @get:Input
    public abstract val force: Property<Boolean>

    @get:OutputFile
    @get:Optional
    public abstract val budgetFile: RegularFileProperty

    @get:Internal
    public var http: ImageHttp? = null

    @get:Internal
    public var env: ((String) -> String?)? = null

    @TaskAction
    public fun generate() {
        val defaultPurpose = parsePurpose(purpose.get())
        val defaultFormat = parseFormat(format.get())
        val entries = ImagePlan.parse(planFile.get().asFile.readText())
        val config =
            ImageProvidersConfig(
                provider = providerName.get(),
                providerOrder = providerOrder.get(),
                dailyImageBudget = dailyImageBudget.get(),
                models = providerModels.get(),
                baseUrls = providerBaseUrls.get(),
                allowPaid = allowPaid.get(),
            ).withEnvOverrides(providerEnv.get())
        val transport = http ?: JavaImageHttp(httpTimeoutSeconds.get().toLong())
        val envLookup = env ?: { key: String -> System.getenv(key) }
        val providers = ImageProviderResolver.resolve(config, envLookup, transport)
        if (providers.isEmpty()) {
            throw GradleException("no image provider configured (check the provider ids and credentials)")
        }
        val budget = ImageBudget(config.dailyImageBudget, budgetFile.orNull?.let { FileImageBudgetStore(it.asFile) })
        val generator = ImageGenerator(providers, budget)
        val outDir = outputDir.get().asFile.apply { mkdirs() }
        val results =
            entries.map { entry ->
                generateEntry(entry, defaultPurpose, defaultFormat, generator, providers, budget, outDir)
            }
        budget.persist()
        writeManifest(planFile.get().asFile.name, results)
        val generated = results.count { it.status == "generated" }
        val skipped = results.count { it.status == "skipped" }
        logger.lifecycle("Image batch complete: $generated generated, $skipped skipped")
    }

    private fun generateEntry(
        entry: ImagePlanEntry,
        defaultPurpose: ImagePurpose,
        defaultFormat: ImageFormat,
        generator: ImageGenerator,
        providers: List<ImageProvider>,
        budget: ImageBudget,
        outDir: File,
    ): BatchEntryResult {
        val request = buildRequest(entry, defaultPurpose, defaultFormat)
        val target = File(outDir, "${entry.id}.${request.format.extension}")
        if (!force.get() && target.isFile) {
            return BatchEntryResult(entry.id, target.name, "skipped", "", "", "")
        }
        val outcome = generator.generateWithOutcome(request)
        val asset = outcome.asset
        val normalized = ImageNormalizer.normalize(asset.bytes, request.dimensions, request.format)
        target.writeBytes(normalized)
        ImageProvenance.write(
            File(outDir, "${entry.id}.provenance.json"),
            request,
            asset,
            providers,
            outcome,
            budget,
        )
        val resolved = providers.firstOrNull { it.id == asset.provider }
        return BatchEntryResult(
            entry.id,
            target.name,
            "generated",
            asset.provider,
            resolved?.model ?: asset.provider,
            resolved?.costTier?.name ?: "FREE",
        )
    }

    private fun buildRequest(
        entry: ImagePlanEntry,
        defaultPurpose: ImagePurpose,
        defaultFormat: ImageFormat,
    ): ImageRequest {
        val resolvedPurpose = entry.purpose?.let { parsePurpose(it) } ?: defaultPurpose
        val resolvedFormat = entry.format?.let { parseFormat(it) } ?: defaultFormat
        val dimensions =
            if (entry.width != null && entry.height != null) {
                ImageDimensions(entry.width, entry.height)
            } else {
                resolvedPurpose.defaultDimensions
            }
        return ImageRequest(entry.prompt, dimensions, resolvedFormat, resolvedPurpose, entry.seed)
    }

    private fun writeManifest(
        planName: String,
        results: List<BatchEntryResult>,
    ) {
        val json =
            buildJsonObject {
                put("plan", planName)
                put("generated", results.count { it.status == "generated" })
                put("skipped", results.count { it.status == "skipped" })
                put(
                    "entries",
                    buildJsonArray {
                        results.forEach { result ->
                            add(
                                buildJsonObject {
                                    put("id", result.id)
                                    put("output", result.output)
                                    put("status", result.status)
                                    put("provider", result.provider)
                                    put("model", result.model)
                                    put("costTier", result.costTier)
                                },
                            )
                        }
                    },
                )
            }
        val file = manifestFile.get().asFile
        file.parentFile?.mkdirs()
        file.writeText(json.toString())
    }

    private fun parsePurpose(raw: String): ImagePurpose =
        try {
            ImageSpecs.parsePurpose(raw)
        } catch (e: ImageGenerationException) {
            throw GradleException(e.message ?: "unknown image purpose '$raw'", e)
        }

    private fun parseFormat(raw: String): ImageFormat =
        try {
            ImageSpecs.parseFormat(raw)
        } catch (e: ImageGenerationException) {
            throw GradleException(e.message ?: "unknown image format '$raw'", e)
        }
}
