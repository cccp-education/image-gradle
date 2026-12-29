package image.bank

import image.provider.HttpStatus
import image.provider.ImageHttp
import kotlinx.serialization.json.JsonObject

public class PixabayImageBank(
    private val apiKey: String,
    private val http: ImageHttp,
    private val baseUrl: String = "https://pixabay.com",
) : ImageBank {
    override val id: String = "pixabay"

    override fun search(query: ImageSourceQuery): List<StockImageCandidate> {
        val url =
            "$baseUrl/api/?key=${encodeQuery(apiKey)}&q=${encodeQuery(query.text)}" +
                "&image_type=photo&per_page=${query.limit}"
        val response = http.get(url, mapOf("Accept" to "application/json"))
        if (!HttpStatus.isSuccess(response.status)) {
            throw ImageBankException("pixabay HTTP ${response.status}")
        }
        val root = parseBankJson(response.body, id)
        return root.array("hits").mapNotNull { element ->
            val hit = element as? JsonObject ?: return@mapNotNull null
            val downloadUrl = hit.text("largeImageURL").ifBlank { hit.text("webformatURL") }
            if (downloadUrl.isBlank()) return@mapNotNull null
            StockImageCandidate(
                id = hit.text("id"),
                bank = this.id,
                title = hit.text("tags"),
                author = hit.text("user"),
                sourcePageUrl = hit.text("pageURL"),
                downloadUrl = downloadUrl,
                width = hit.int("imageWidth"),
                height = hit.int("imageHeight"),
                license = ImageLicense.ROYALTY_FREE,
                licenseUrl = "https://pixabay.com/service/license-summary/",
            )
        }
    }

    override fun download(candidate: StockImageCandidate): ByteArray = downloadImage(http, candidate.downloadUrl, id)
}
