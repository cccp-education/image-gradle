package image.provider

import image.ImageAsset
import image.ImageGenerationException
import image.ImageProvider
import image.ImageRequest
import java.net.URLEncoder

class PollinationsImageProvider(
    private val model: String = "flux",
    private val http: ImageHttp,
    private val baseUrl: String = "https://image.pollinations.ai",
) : ImageProvider {
    override val id: String = "pollinations"

    override fun generate(request: ImageRequest): ImageAsset {
        val prompt = URLEncoder.encode(request.prompt, Charsets.UTF_8).replace("+", "%20")
        val seed = request.seed?.toString() ?: "0"
        val url =
            "$baseUrl/prompt/$prompt?width=${request.dimensions.width}&height=${request.dimensions.height}" +
                "&model=$model&nologo=true&seed=$seed"
        val response = http.get(url)
        if (response.status !in 200..299) {
            throw ImageGenerationException("pollinations HTTP ${response.status}")
        }
        if (!response.contentType.startsWith("image/", ignoreCase = true)) {
            throw ImageGenerationException("pollinations returned a non-image response")
        }
        return ImageAsset(request.format, request.dimensions, response.body, id, request.prompt)
    }
}
