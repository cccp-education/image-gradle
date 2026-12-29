package image.provider

import image.ImageBudget
import image.ImageDimensions
import image.ImageFormat
import image.ImageGenerator
import image.ImageNormalizer
import image.ImagePurpose
import image.ImageRequest
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.Optional
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.TaskAction
import org.gradle.work.DisableCachingByDefault

@DisableCachingByDefault(because = "Calls external image providers; up-to-date checks handle repeats")
public abstract class GenerateImageTask : DefaultTask() {
    @get:Input
    public abstract val prompt: Property<String>

    @get:Input
    public abstract val purpose: Property<String>

    @get:Input
    public abstract val format: Property<String>

    @get:Input
    public abstract val providerName: Property<String>

    @get:Input
    public abstract val providerOrder: ListProperty<String>

    @get:Input
    @get:Optional
    public abstract val width: Property<Int>

    @get:Input
    @get:Optional
    public abstract val height: Property<Int>

    @get:Input
    @get:Optional
    public abstract val seed: Property<Long>

    @get:Input
    public abstract val dailyImageBudget: Property<Int>

    @get:OutputFile
    public abstract val output: RegularFileProperty

    @get:Internal
    public var http: ImageHttp? = null

    @get:Internal
    public var env: ((String) -> String?)? = null

    @TaskAction
    public fun generate() {
        val rawPrompt = prompt.get()
        if (rawPrompt.isBlank()) {
            throw GradleException("image prompt must not be blank (set image { prompt } or -Pimage.prompt)")
        }
        val imagePurpose = parseImagePurpose(purpose.get())
        val imageFormat = parseImageFormat(format.get())
        val request = ImageRequest(rawPrompt, resolveDimensions(imagePurpose), imageFormat, imagePurpose, seed.orNull)
        val config =
            ImageProvidersConfig(
                provider = providerName.get(),
                providerOrder = providerOrder.get(),
                dailyImageBudget = dailyImageBudget.get(),
            )
        val transport = http ?: JavaImageHttp()
        val envLookup = env ?: { key: String -> System.getenv(key) }
        val providers = ImageProviderResolver.resolve(config, envLookup, transport)
        if (providers.isEmpty()) {
            throw GradleException("no image provider configured (check the provider ids and credentials)")
        }
        val asset = ImageGenerator(providers, ImageBudget(config.dailyImageBudget)).generate(request)
        val normalized = ImageNormalizer.normalize(asset.bytes, request.dimensions, request.format)
        val target = output.get().asFile
        target.parentFile?.mkdirs()
        target.writeBytes(normalized)
        logger.lifecycle("Image generated with ${asset.provider} (${normalized.size} bytes): ${target.path}")
    }

    private fun resolveDimensions(imagePurpose: ImagePurpose): ImageDimensions {
        val hasWidth = width.isPresent
        val hasHeight = height.isPresent
        if (hasWidth != hasHeight) {
            throw GradleException("image width and height must be set together")
        }
        if (!hasWidth) return imagePurpose.defaultDimensions
        return ImageDimensions(width.get(), height.get())
    }

    private fun parseImagePurpose(raw: String): ImagePurpose =
        ImagePurpose.entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) }
            ?: throw GradleException(
                "unknown image purpose '$raw' (expected one of ${ImagePurpose.entries.joinToString()})",
            )

    private fun parseImageFormat(raw: String): ImageFormat {
        val value = raw.trim()
        return ImageFormat.entries.firstOrNull {
            it.name.equals(value, ignoreCase = true) ||
                it.extension.equals(value.removePrefix("."), ignoreCase = true)
        } ?: throw GradleException(
            "unknown image format '$raw' (expected one of ${ImageFormat.entries.joinToString()})",
        )
    }
}
