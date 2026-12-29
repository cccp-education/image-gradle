package image.provider

import image.ImageAsset
import image.ImageFormat
import image.ImageGenerationException
import image.ImageProvider
import image.ImageRequest
import java.net.URLEncoder

public class PollinationsImageProvider(
    private val model: String = "flux",
    private val http: ImageHttp,
    private val baseUrl: String = "https://image.pollinations.ai",
) : ImageProvider {
    override val id: String = "pollinations"

    override fun generate(request: ImageRequest): ImageAsset {
        val response = http.get(buildUrl(request))
        requireSuccess(response)
        requireImageContent(response)
        val format = ImageFormat.fromMimeType(response.contentType) ?: request.format
        return ImageAsset(format, request.dimensions, response.body, id, request.prompt)
    }

    private fun buildUrl(request: ImageRequest): String {
        val prompt = URLEncoder.encode(request.prompt, Charsets.UTF_8).replace("+", "%20")
        val seed = request.seed?.toString() ?: "0"
        return "$baseUrl/prompt/$prompt?width=${request.dimensions.width}&height=${request.dimensions.height}" +
            "&model=$model&nologo=true&seed=$seed"
    }

    private fun requireSuccess(response: ImageHttpResponse) {
        if (!HttpStatus.isSuccess(response.status)) {
            throw ImageGenerationException("pollinations HTTP ${response.status}")
        }
    }

    private fun requireImageContent(response: ImageHttpResponse) {
        if (!response.contentType.startsWith("image/", ignoreCase = true)) {
            throw ImageGenerationException("pollinations returned a non-image response")
        }
    }
}
