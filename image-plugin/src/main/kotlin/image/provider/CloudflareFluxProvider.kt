package image.provider

import image.ImageAsset
import image.ImageGenerationException
import image.ImageProvider
import image.ImageRequest
import image.ProviderKeyPool
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.Base64

private val providerJson = Json { ignoreUnknownKeys = true }

@Serializable
private data class CloudflareRequest(
    val prompt: String,
    val steps: Int,
    val seed: Long? = null,
)

@Serializable
private data class CloudflareResult(
    val image: String = "",
)

@Serializable
private data class CloudflareResponse(
    val result: CloudflareResult? = null,
)

public class CloudflareFluxProvider(
    private val accountId: String,
    private val tokens: ProviderKeyPool,
    private val model: String = "@cf/black-forest-labs/flux-1-schnell",
    private val steps: Int = 4,
    private val http: ImageHttp,
    private val baseUrl: String = "https://api.cloudflare.com/client/v4",
) : ImageProvider {
    override val id: String = "cloudflare-flux"

    override fun generate(request: ImageRequest): ImageAsset {
        val token = requireToken()
        val response = post(request, token)
        val encoded = requireImage(parse(response))
        return ImageAsset(request.format, request.dimensions, decodeBase64(encoded), id, request.prompt)
    }

    private fun requireToken(): String {
        val token = tokens.next()
        if (token == null) throw ImageGenerationException("cloudflare-flux missing credentials")
        return token
    }

    private fun post(
        request: ImageRequest,
        token: String,
    ): ImageHttpResponse {
        val payload = CloudflareRequest(request.prompt, steps.coerceIn(1, 8), request.seed)
        val response =
            http.postJson(
                "$baseUrl/accounts/$accountId/ai/run/$model",
                mapOf("Authorization" to "Bearer $token"),
                providerJson.encodeToString(payload),
            )
        if (!HttpStatus.isSuccess(response.status)) {
            throw ImageGenerationException("cloudflare-flux HTTP ${response.status}")
        }
        return response
    }

    private fun parse(response: ImageHttpResponse): CloudflareResponse =
        runCatching {
            providerJson.decodeFromString<CloudflareResponse>(response.body.toString(Charsets.UTF_8))
        }.getOrNull()
            ?: throw ImageGenerationException("cloudflare-flux returned invalid JSON")

    private fun requireImage(parsed: CloudflareResponse): String {
        val image = parsed.result?.image
        if (image.isNullOrBlank()) throw ImageGenerationException("cloudflare-flux returned no image")
        return image
    }

    private fun decodeBase64(encoded: String): ByteArray =
        runCatching { Base64.getDecoder().decode(encoded) }
            .getOrElse { throw ImageGenerationException("cloudflare-flux returned invalid base64", it) }
}
