package image.bank

import image.provider.ImageHttp
import kotlinx.serialization.json.JsonObject

public class OpenverseImageBank(
    http: ImageHttp,
    private val baseUrl: String = "https://api.openverse.org",
    retryMaxAttempts: Int = DEFAULT_RETRY_MAX_ATTEMPTS,
    retryBaseDelayMillis: Long = DEFAULT_RETRY_BASE_DELAY_MILLIS,
    sleeper: (Long) -> Unit = { Thread.sleep(it) },
) : ImageBank {
    override val id: String = "openverse"
    private val transport = ImageBankHttp(http, retryMaxAttempts, retryBaseDelayMillis, sleeper)

    override fun search(query: ImageSourceQuery): List<StockImageCandidate> {
        val url =
            buildString {
                append("$baseUrl/v1/images/?q=${encodeQuery(query.text)}")
                append("&page_size=${query.limit}")
                append("&page=${query.page}")
                append("&license_type=commercial")
                query.language?.takeIf { it.isNotBlank() }?.let { append("&language=${encodeQuery(it)}") }
            }
        val response = transport.get(url, mapOf("Accept" to "application/json"), id)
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

    override fun download(candidate: StockImageCandidate): ByteArray = transport.downloadCandidate(candidate, id)
}
