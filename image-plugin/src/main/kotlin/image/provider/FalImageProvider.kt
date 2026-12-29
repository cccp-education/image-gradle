package image.provider

import image.ImageAsset
import image.ImageFormat
import image.ImageGenerationException
import image.ImageProvider
import image.ImageRequest
import image.ProviderKeyPool
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.IOException

private val providerJson = Json { ignoreUnknownKeys = true }

@Serializable
private data class FalRequest(
    val prompt: String,
    @SerialName("image_size") val imageSize: FalImageSize,
    val seed: Long? = null,
)

@Serializable
private data class FalImageSize(
    val width: Int,
    val height: Int,
)

@Serializable
private data class FalImage(
    val url: String = "",
)

@Serializable
private data class FalResponse(
    val images: List<FalImage> = emptyList(),
)

private data class DownloadOutcome(
    val response: ImageHttpResponse?,
    val retryable: Boolean,
    val error: String?,
)

public class FalImageProvider(
    private val keys: ProviderKeyPool,
    private val model: String = "fal-ai/flux/schnell",
    private val http: ImageHttp,
    private val baseUrl: String = "https://fal.run",
    private val downloadMaxAttempts: Int = 3,
    private val downloadBackoffMillis: Long = 250L,
    private val sleeper: (Long) -> Unit = { Thread.sleep(it) },
) : ImageProvider {
    override val id: String = "fal"

    init {
        require(downloadMaxAttempts >= 1) { "downloadMaxAttempts must be >= 1" }
        require(downloadBackoffMillis >= 0) { "downloadBackoffMillis must not be negative" }
    }

    override fun generate(request: ImageRequest): ImageAsset {
        val apiKey = requireKey()
        val generation = postGeneration(request, apiKey)
        val url = requireUrl(parse(generation))
        val download = downloadWithRetry(url)
        requireImageContent(download)
        val format = ImageFormat.fromMimeType(download.contentType) ?: request.format
        return ImageAsset(format, request.dimensions, download.body, id, request.prompt)
    }

    private fun requireKey(): String = keys.next() ?: throw ImageGenerationException("fal missing credentials")

    private fun postGeneration(
        request: ImageRequest,
        apiKey: String,
    ): ImageHttpResponse {
        val payload =
            FalRequest(
                prompt = request.prompt,
                imageSize = FalImageSize(request.dimensions.width, request.dimensions.height),
                seed = request.seed,
            )
        val generation =
            try {
                http.postJson(
                    "$baseUrl/$model",
                    mapOf("Authorization" to "Key $apiKey", "Content-Type" to "application/json"),
                    providerJson.encodeToString(payload),
                )
            } catch (e: IOException) {
                throw ImageGenerationException("fal generation failed: ${e.message ?: "I/O error"}", e)
            }
        if (!HttpStatus.isSuccess(generation.status)) {
            throw ImageGenerationException("fal HTTP ${generation.status}")
        }
        return generation
    }

    private fun parse(generation: ImageHttpResponse): FalResponse =
        runCatching {
            providerJson.decodeFromString<FalResponse>(generation.body.toString(Charsets.UTF_8))
        }.getOrNull()
            ?: throw ImageGenerationException("fal returned invalid JSON")

    private fun requireUrl(parsed: FalResponse): String =
        parsed.images
            .firstOrNull()
            ?.url
            ?.takeIf { it.isNotBlank() }
            ?: throw ImageGenerationException("fal returned no image")

    private fun requireImageContent(download: ImageHttpResponse) {
        if (!download.contentType.startsWith("image/", ignoreCase = true)) {
            throw ImageGenerationException("fal download returned a non-image response")
        }
    }

    private fun downloadWithRetry(url: String): ImageHttpResponse {
        var lastError = "download failed"
        for (attempt in 1..downloadMaxAttempts) {
            val outcome = tryDownload(url)
            outcome.response?.let { return it }
            if (!outcome.retryable) {
                throw ImageGenerationException(outcome.error ?: "fal download failed")
            }
            lastError = outcome.error ?: lastError
            if (attempt < downloadMaxAttempts) {
                sleeper(downloadBackoffMillis * (1L shl (attempt - 1)))
            }
        }
        throw ImageGenerationException("fal download failed after $downloadMaxAttempts attempts: $lastError")
    }

    private fun tryDownload(url: String): DownloadOutcome =
        try {
            val response = http.get(url)
            when {
                HttpStatus.isSuccess(response.status) -> DownloadOutcome(response, false, null)
                isTransient(response.status) -> DownloadOutcome(null, true, "HTTP ${response.status}")
                else -> DownloadOutcome(null, false, "fal download HTTP ${response.status}")
            }
        } catch (e: IOException) {
            DownloadOutcome(null, true, e.message ?: "I/O error")
        }

    private fun isTransient(status: Int): Boolean =
        status == HttpStatus.TOO_MANY_REQUESTS ||
            status in HttpStatus.SERVER_ERROR_MIN..HttpStatus.SERVER_ERROR_MAX
}
