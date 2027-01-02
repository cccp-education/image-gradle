package image.bank

import image.provider.ImageHttp
import kotlinx.serialization.json.JsonObject

public class PexelsImageBank(
    private val apiKey: String,
    http: ImageHttp,
    private val baseUrl: String = "https://api.pexels.com",
    retryMaxAttempts: Int = DEFAULT_RETRY_MAX_ATTEMPTS,
    retryBaseDelayMillis: Long = DEFAULT_RETRY_BASE_DELAY_MILLIS,
    sleeper: (Long) -> Unit = { Thread.sleep(it) },
) : ImageBank {
    override val id: String = "pexels"
    private val transport = ImageBankHttp(http, retryMaxAttempts, retryBaseDelayMillis, sleeper)

    override fun search(query: ImageSourceQuery): List<StockImageCandidate> {
        val url = "$baseUrl/v1/search?query=${encodeQuery(query.text)}&per_page=${query.limit}&page=${query.page}"
        val response = transport.get(url, mapOf("Authorization" to apiKey), id)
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

    override fun download(candidate: StockImageCandidate): ByteArray = transport.downloadCandidate(candidate, id)
}
