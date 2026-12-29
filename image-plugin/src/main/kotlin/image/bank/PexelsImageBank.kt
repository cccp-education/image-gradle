package image.bank

import image.provider.HttpStatus
import image.provider.ImageHttp
import kotlinx.serialization.json.JsonObject

public class PexelsImageBank(
    private val apiKey: String,
    private val http: ImageHttp,
    private val baseUrl: String = "https://api.pexels.com",
) : ImageBank {
    override val id: String = "pexels"

    override fun search(query: ImageSourceQuery): List<StockImageCandidate> {
        val url = "$baseUrl/v1/search?query=${encodeQuery(query.text)}&per_page=${query.limit}"
        val response = http.get(url, mapOf("Authorization" to apiKey))
        if (!HttpStatus.isSuccess(response.status)) {
            throw ImageBankException("pexels HTTP ${response.status}")
        }
        val root = parseBankJson(response.body, id)
        return root.array("photos").mapNotNull { element ->
            val photo = element as? JsonObject ?: return@mapNotNull null
            val downloadUrl =
                photo.obj("src")?.text("original").orEmpty().ifBlank {
                    photo.obj("src")?.text("large2x").orEmpty()
                }
            if (downloadUrl.isBlank()) return@mapNotNull null
            StockImageCandidate(
                id = photo.text("id"),
                bank = this.id,
                title = photo.text("alt"),
                author = photo.text("photographer"),
                sourcePageUrl = photo.text("url"),
                downloadUrl = downloadUrl,
                width = photo.int("width"),
                height = photo.int("height"),
                license = ImageLicense.ROYALTY_FREE,
                licenseUrl = "https://www.pexels.com/license/",
            )
        }
    }

    override fun download(candidate: StockImageCandidate): ByteArray = downloadImage(http, candidate.downloadUrl, id)
}
