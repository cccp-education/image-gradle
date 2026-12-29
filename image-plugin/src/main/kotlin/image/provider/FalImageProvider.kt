package image.provider

import image.ImageAsset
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

class FalImageProvider(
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
        val apiKey = keys.next() ?: throw ImageGenerationException("fal missing credentials")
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
        if (generation.status !in 200..299) {
            throw ImageGenerationException("fal HTTP ${generation.status}")
        }
        val parsed =
            runCatching {
                providerJson.decodeFromString<FalResponse>(generation.body.toString(Charsets.UTF_8))
            }.getOrNull()
                ?: throw ImageGenerationException("fal returned invalid JSON")
        val url =
            parsed.images
                .firstOrNull()
                ?.url
                ?.takeIf { it.isNotBlank() }
                ?: throw ImageGenerationException("fal returned no image")
        val download = downloadWithRetry(url)
        if (!download.contentType.startsWith("image/", ignoreCase = true)) {
            throw ImageGenerationException("fal download returned a non-image response")
        }
        return ImageAsset(request.format, request.dimensions, download.body, id, request.prompt)
    }

    private fun downloadWithRetry(url: String): ImageHttpResponse {
        var lastError = "download failed"
        for (attempt in 1..downloadMaxAttempts) {
            try {
                val response = http.get(url)
                if (response.status in 200..299) return response
                if (!isTransient(response.status)) {
                    throw ImageGenerationException("fal download HTTP ${response.status}")
                }
                lastError = "HTTP ${response.status}"
            } catch (e: ImageGenerationException) {
                throw e
            } catch (e: IOException) {
                lastError = e.message ?: "I/O error"
            }
            if (attempt < downloadMaxAttempts) {
                sleeper(downloadBackoffMillis * (1L shl (attempt - 1)))
            }
        }
        throw ImageGenerationException("fal download failed after $downloadMaxAttempts attempts: $lastError")
    }

    private fun isTransient(status: Int): Boolean = status == 429 || status in 500..599
}
