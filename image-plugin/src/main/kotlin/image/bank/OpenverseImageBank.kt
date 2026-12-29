package image.bank

import image.provider.HttpStatus
import image.provider.ImageHttp
import kotlinx.serialization.json.JsonObject

public class OpenverseImageBank(
    private val http: ImageHttp,
    private val baseUrl: String = "https://api.openverse.org",
) : ImageBank {
    override val id: String = "openverse"

    override fun search(query: ImageSourceQuery): List<StockImageCandidate> {
        val url =
            "$baseUrl/v1/images/?q=${encodeQuery(query.text)}&page_size=${query.limit}" +
                "&license_type=commercial"
        val response = http.get(url, mapOf("Accept" to "application/json"))
        if (!HttpStatus.isSuccess(response.status)) {
            throw ImageBankException("openverse HTTP ${response.status}")
        }
        val root = parseBankJson(response.body, id)
        return root.array("results").mapNotNull { element ->
            if (element !is JsonObject) return@mapNotNull null
            val id = element.text("id")
            val downloadUrl = element.text("url").ifBlank { element.text("thumbnail") }
            if (id.isBlank() || downloadUrl.isBlank()) return@mapNotNull null
            StockImageCandidate(
                id = id,
                bank = this.id,
                title = element.text("title"),
                author = element.text("creator"),
                sourcePageUrl = element.text("foreign_landing_url"),
                downloadUrl = downloadUrl,
                width = element.int("width"),
                height = element.int("height"),
                license = ImageLicense.fromCode(element.text("license")),
                licenseUrl = element.text("license_url").ifBlank { null },
            )
        }
    }

    override fun download(candidate: StockImageCandidate): ByteArray = downloadImage(http, candidate.downloadUrl, id)
}
