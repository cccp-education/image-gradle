package image.bank

import image.ImageNormalizer
import image.ImagePurpose
import image.ImageRequest
import image.provider.ImageHttp
import image.provider.JavaImageHttp
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.MapProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.Optional
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.TaskAction
import org.gradle.work.DisableCachingByDefault
import java.io.File

@DisableCachingByDefault(because = "Searches external image banks; attribution sidecar tracks provenance")
public abstract class SourceImageTask : DefaultTask() {
    @get:Input
    public abstract val query: Property<String>

    @get:Input
    public abstract val purpose: Property<String>

    @get:Input
    public abstract val bankName: Property<String>

    @get:Input
    public abstract val bankOrder: ListProperty<String>

    @get:Input
    public abstract val page: Property<Int>

    @get:Input
    public abstract val language: Property<String>

    @get:Input
    public abstract val minWidth: Property<Int>

    @get:Input
    public abstract val minHeight: Property<Int>

    @get:Input
    public abstract val unsplashUtmSource: Property<String>

    @get:Input
    public abstract val unsplashOrderBy: Property<String>

    @get:Input
    public abstract val unsplashContentFilter: Property<String>

    @get:Input
    public abstract val unsplashLang: Property<String>

    @get:Input
    public abstract val bankBaseUrls: MapProperty<String, String>

    @get:Input
    public abstract val bankEnv: MapProperty<String, String>

    @get:Input
    public abstract val licenseCommercialUse: Property<Boolean>

    @get:Input
    public abstract val licenseAttributionAllowed: Property<Boolean>

    @get:Input
    public abstract val licenseAttributionRequired: Property<Boolean>

    @get:Input
    public abstract val licenseAllowNoDerivatives: Property<Boolean>

    @get:Input
    public abstract val httpTimeoutSeconds: Property<Int>

    @get:Input
    public abstract val retryMaxAttempts: Property<Int>

    @get:Input
    public abstract val retryBaseDelayMillis: Property<Long>

    @get:OutputFile
    public abstract val output: RegularFileProperty

    /** Optional attribution sidecar output. */
    @get:OutputFile
    @get:Optional
    public abstract val attributionFile: RegularFileProperty

    @get:Internal
    public var http: ImageHttp? = null

    @get:Internal
    public var env: ((String) -> String?)? = null

    @TaskAction
    public fun source() {
        val rawQuery = query.get()
        if (rawQuery.isBlank()) {
            throw GradleException(
                "image source query must not be blank (set image { sourceQuery } or -Pimage.source.query)",
            )
        }
        val imagePurpose = parsePurpose(purpose.get())
        val queryPage = validatePositive("page", page.get())
        val minWidthPx = validateNonNegative("minWidth", minWidth.get())
        val minHeightPx = validateNonNegative("minHeight", minHeight.get())
        val policy =
            LicensePolicy(
                commercialUse = licenseCommercialUse.get(),
                attributionAllowed = licenseAttributionAllowed.get(),
                attributionRequired = licenseAttributionRequired.get(),
                allowNoDerivatives = licenseAllowNoDerivatives.get(),
            )
        val config =
            ImageBanksConfig(
                bank = bankName.get(),
                bankOrder = bankOrder.get(),
                licensePolicy = policy,
                unsplashUtmSource = unsplashUtmSource.get(),
                unsplashOrderBy = unsplashOrderBy.get(),
                unsplashContentFilter = unsplashContentFilter.get(),
                unsplashLang = unsplashLang.get(),
                baseUrls = bankBaseUrls.get(),
                retryMaxAttempts = retryMaxAttempts.get(),
                retryBaseDelayMillis = retryBaseDelayMillis.get(),
            ).withEnvOverrides(bankEnv.get())
        val transport = http ?: JavaImageHttp(httpTimeoutSeconds.get().toLong())
        val envLookup = env ?: { key: String -> System.getenv(key) }
        val banks = ImageBankResolver(config, envLookup, transport).resolve()
        val languageCode =
            this.language.orNull
                ?.trim()
                ?.takeIf { it.isNotBlank() }
        val sourced =
            ImageSourcer(banks, config.licensePolicy)
                .source(
                    ImageSourceQuery(
                        text = rawQuery,
                        purpose = imagePurpose,
                        language = languageCode,
                        limit = 20,
                        page = queryPage,
                        minWidth = minWidthPx,
                        minHeight = minHeightPx,
                    ),
                )
        val request = ImageRequest.forPurpose(rawQuery, imagePurpose)
        val normalized = ImageNormalizer.normalize(sourced.bytes, request.dimensions, request.format)
        val target = output.get().asFile
        target.parentFile?.mkdirs()
        target.writeBytes(normalized)
        val sidecar =
            attributionFile.orNull?.asFile
                ?: File(target.parentFile, "${target.nameWithoutExtension}.attribution.json")
        writeSidecar(sidecar, sourced.attribution())
        logger.lifecycle("Image sourced from ${sourced.candidate.bank} (${normalized.size} bytes): ${target.path}")
    }

    private fun writeSidecar(
        sidecar: File,
        attribution: ImageAttribution,
    ) {
        sidecar.parentFile?.mkdirs()
        sidecar.writeText(AttributionSidecar.serialize(attribution))
    }

    private fun parsePurpose(raw: String): ImagePurpose =
        ImagePurpose.entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) }
            ?: throw GradleException(
                "unknown image purpose '$raw' (expected one of ${ImagePurpose.entries.joinToString()})",
            )

    private fun validatePositive(
        name: String,
        value: Int,
    ): Int {
        if (value <= 0) {
            throw GradleException("image source $name must be positive: $value")
        }
        return value
    }

    private fun validateNonNegative(
        name: String,
        value: Int,
    ): Int {
        if (value < 0) {
            throw GradleException("image source $name must not be negative: $value")
        }
        return value
    }
}
