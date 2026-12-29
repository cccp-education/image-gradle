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
import java.util.Base64

private val providerJson = Json { ignoreUnknownKeys = true }

@Serializable
private data class GeminiRequest(
    val contents: List<GeminiContentInput>,
    val generationConfig: GeminiGenerationConfig,
)

@Serializable
private data class GeminiContentInput(
    val parts: List<GeminiTextPart>,
)

@Serializable
private data class GeminiTextPart(
    val text: String,
)

@Serializable
private data class GeminiGenerationConfig(
    val responseModalities: List<String>,
)

@Serializable
private data class GeminiResponse(
    val candidates: List<GeminiCandidate> = emptyList(),
)

@Serializable
private data class GeminiCandidate(
    val content: GeminiContent? = null,
)

@Serializable
private data class GeminiContent(
    val parts: List<GeminiPart> = emptyList(),
)

@Serializable
private data class GeminiPart(
    val inlineData: GeminiInline? = null,
    @SerialName("inline_data") val inlineDataSnake: GeminiInline? = null,
)

@Serializable
private data class GeminiInline(
    val data: String = "",
    val mimeType: String? = null,
    @SerialName("mime_type") val mimeTypeSnake: String? = null,
)

public class GeminiImageProvider(
    private val keys: ProviderKeyPool,
    private val model: String = "gemini-2.5-flash-image",
    private val http: ImageHttp,
    private val baseUrl: String = "https://generativelanguage.googleapis.com/v1beta",
) : ImageProvider {
    override val id: String = "gemini"

    override fun generate(request: ImageRequest): ImageAsset {
        val key = requireKey()
        val response = post(request, key)
        val encoded = requireImage(decode(response))
        return ImageAsset(request.format, request.dimensions, decodeBase64(encoded), id, request.prompt)
    }

    private fun requireKey(): String = keys.next() ?: throw ImageGenerationException("gemini missing credentials")

    private fun post(
        request: ImageRequest,
        key: String,
    ): ImageHttpResponse {
        val payload =
            GeminiRequest(
                contents = listOf(GeminiContentInput(parts = listOf(GeminiTextPart(request.prompt)))),
                generationConfig = GeminiGenerationConfig(responseModalities = listOf("IMAGE")),
            )
        val response =
            http.postJson(
                "$baseUrl/models/$model:generateContent",
                mapOf("x-goog-api-key" to key),
                providerJson.encodeToString(payload),
            )
        if (!HttpStatus.isSuccess(response.status)) {
            throw ImageGenerationException("gemini HTTP ${response.status}")
        }
        return response
    }

    private fun decode(response: ImageHttpResponse): GeminiResponse =
        runCatching {
            providerJson.decodeFromString<GeminiResponse>(response.body.toString(Charsets.UTF_8))
        }.getOrNull()
            ?: throw ImageGenerationException("gemini returned invalid JSON")

    private fun requireImage(parsed: GeminiResponse): String {
        val parts =
            parsed.candidates
                .firstOrNull()
                ?.content
                ?.parts
                .orEmpty()
        val inline =
            parts.firstNotNullOfOrNull { it.inlineData ?: it.inlineDataSnake }
                ?: throw ImageGenerationException("gemini returned no image")
        if (inline.data.isBlank()) throw ImageGenerationException("gemini returned no image")
        return inline.data
    }

    private fun decodeBase64(encoded: String): ByteArray =
        runCatching { Base64.getDecoder().decode(encoded) }
            .getOrElse { throw ImageGenerationException("gemini returned invalid base64", it) }
}
