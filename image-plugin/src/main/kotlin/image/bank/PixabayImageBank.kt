package image.bank

import image.provider.ImageHttp
import kotlinx.serialization.json.JsonObject

public class PixabayImageBank(
    private val apiKey: String,
    http: ImageHttp,
    private val baseUrl: String = "https://pixabay.com",
    retryMaxAttempts: Int = DEFAULT_RETRY_MAX_ATTEMPTS,
    retryBaseDelayMillis: Long = DEFAULT_RETRY_BASE_DELAY_MILLIS,
    sleeper: (Long) -> Unit = { Thread.sleep(it) },
) : ImageBank {
    override val id: String = "pixabay"
    private val transport = ImageBankHttp(http, retryMaxAttempts, retryBaseDelayMillis, sleeper)

    override fun search(query: ImageSourceQuery): List<StockImageCandidate> {
        val url =
            buildString {
                append("$baseUrl/api/?key=${encodeQuery(apiKey)}&q=${encodeQuery(query.text)}")
                append("&image_type=photo&per_page=${query.limit}&page=${query.page}")
                query.language?.takeIf { it.isNotBlank() }?.let { append("&lang=${encodeQuery(it)}") }
            }
        val response = transport.get(url, mapOf("Accept" to "application/json"), id)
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

    override fun download(candidate: StockImageCandidate): ByteArray = transport.downloadCandidate(candidate, id)
}
