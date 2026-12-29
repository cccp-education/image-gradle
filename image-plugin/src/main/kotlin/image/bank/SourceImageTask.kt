package image.bank

import image.ImageNormalizer
import image.ImagePurpose
import image.ImageRequest
import image.provider.ImageHttp
import image.provider.JavaImageHttp
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.Internal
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
    public abstract val unsplashUtmSource: Property<String>

    @get:Input
    public abstract val unsplashOrderBy: Property<String>

    @get:Input
    public abstract val unsplashContentFilter: Property<String>

    @get:Input
    public abstract val unsplashLang: Property<String>

    @get:OutputFile
    public abstract val output: RegularFileProperty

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
        val config =
            ImageBanksConfig(
                bank = bankName.get(),
                bankOrder = bankOrder.get(),
                licensePolicy = LicensePolicy(),
                unsplashUtmSource = unsplashUtmSource.get(),
                unsplashOrderBy = unsplashOrderBy.get(),
                unsplashContentFilter = unsplashContentFilter.get(),
                unsplashLang = unsplashLang.get(),
            )
        val transport = http ?: JavaImageHttp()
        val envLookup = env ?: { key: String -> System.getenv(key) }
        val banks = ImageBankResolver(config, envLookup, transport).resolve()
        val sourced =
            ImageSourcer(banks, config.licensePolicy)
                .source(ImageSourceQuery(rawQuery, imagePurpose, limit = 20))
        val request = ImageRequest.forPurpose(rawQuery, imagePurpose)
        val normalized = ImageNormalizer.normalize(sourced.bytes, request.dimensions, request.format)
        val target = output.get().asFile
        target.parentFile?.mkdirs()
        target.writeBytes(normalized)
        writeSidecar(target, sourced.attribution())
        logger.lifecycle("Image sourced from ${sourced.candidate.bank} (${normalized.size} bytes): ${target.path}")
    }

    private fun writeSidecar(
        target: File,
        attribution: ImageAttribution,
    ) {
        val sidecar = File(target.parentFile, "${target.nameWithoutExtension}.attribution.json")
        val json =
            buildJsonObject {
                put("bank", attribution.bank)
                put("candidateId", attribution.candidateId)
                put("title", attribution.title)
                put("author", attribution.author)
                put("license", attribution.license.name)
                put("licenseUrl", attribution.licenseUrl ?: "")
                put("sourcePageUrl", attribution.sourcePageUrl)
                put("downloadUrl", attribution.downloadUrl)
                put("authorProfileUrl", attribution.authorProfileUrl ?: "")
                put("downloadLocationUrl", attribution.downloadLocationUrl ?: "")
            }
        sidecar.writeText(json.toString())
    }

    private fun parsePurpose(raw: String): ImagePurpose =
        ImagePurpose.entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) }
            ?: throw GradleException(
                "unknown image purpose '$raw' (expected one of ${ImagePurpose.entries.joinToString()})",
            )
}
