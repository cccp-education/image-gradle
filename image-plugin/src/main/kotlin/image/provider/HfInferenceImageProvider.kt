package image.provider

import image.ImageAsset
import image.ImageFormat
import image.ImageGenerationException
import image.ImageProvider
import image.ImageRequest
import image.ProviderKeyPool
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val providerJson = Json { ignoreUnknownKeys = true }

@Serializable
private data class HfRequest(
    val inputs: String,
)

/**
 * Shared binary text-to-image adapter for Hugging Face Inference: the provider
 * answers with the image bytes directly (a binary image content type).
 * HuggingFace and Qwen-Image only differ by id and model.
 */
public open class HfInferenceImageProvider(
    private val providerId: String,
    private val tokens: ProviderKeyPool,
    private val model: String,
    private val http: ImageHttp,
    private val baseUrl: String = "https://api-inference.huggingface.co/models",
) : ImageProvider {
    final override val id: String get() = providerId

    final override fun generate(request: ImageRequest): ImageAsset {
        val token = requireToken()
        val response = post(request, token)
        requireSuccess(response)
        requireImageContent(response)
        val format = ImageFormat.fromMimeType(response.contentType) ?: request.format
        return ImageAsset(format, request.dimensions, response.body, providerId, request.prompt)
    }

    private fun requireToken(): String {
        val token = tokens.next()
        if (token == null) throw ImageGenerationException("$providerId missing credentials")
        return token
    }

    private fun post(
        request: ImageRequest,
        token: String,
    ): ImageHttpResponse =
        http.postJson(
            "$baseUrl/$model",
            mapOf("Authorization" to "Bearer $token", "Accept" to "image/png"),
            providerJson.encodeToString(HfRequest(request.prompt)),
        )

    private fun requireSuccess(response: ImageHttpResponse) {
        if (!HttpStatus.isSuccess(response.status)) {
            throw ImageGenerationException("$providerId HTTP ${response.status}")
        }
    }

    private fun requireImageContent(response: ImageHttpResponse) {
        if (!response.contentType.startsWith("image/", ignoreCase = true)) {
            throw ImageGenerationException("$providerId returned a non-image response")
        }
    }
}

public class HuggingFaceImageProvider(
    tokens: ProviderKeyPool,
    model: String = "black-forest-labs/FLUX.1-schnell",
    http: ImageHttp,
    baseUrl: String = "https://api-inference.huggingface.co/models",
) : HfInferenceImageProvider("huggingface", tokens, model, http, baseUrl)

public class QwenImageProvider(
    tokens: ProviderKeyPool,
    model: String = "Qwen/Qwen-Image",
    http: ImageHttp,
    baseUrl: String = "https://api-inference.huggingface.co/models",
) : HfInferenceImageProvider("qwen-image", tokens, model, http, baseUrl)
