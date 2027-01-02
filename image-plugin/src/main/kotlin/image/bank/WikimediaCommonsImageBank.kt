package image.bank

import image.provider.ImageHttp
import kotlinx.serialization.json.JsonObject

public class WikimediaCommonsImageBank(
    http: ImageHttp,
    private val baseUrl: String = "https://commons.wikimedia.org",
    retryMaxAttempts: Int = DEFAULT_RETRY_MAX_ATTEMPTS,
    retryBaseDelayMillis: Long = DEFAULT_RETRY_BASE_DELAY_MILLIS,
    sleeper: (Long) -> Unit = { Thread.sleep(it) },
) : ImageBank {
    override val id: String = "wikimedia"
    private val transport = ImageBankHttp(http, retryMaxAttempts, retryBaseDelayMillis, sleeper)

    override fun search(query: ImageSourceQuery): List<StockImageCandidate> {
        val offset = (query.page - 1) * query.limit
        val url =
            "$baseUrl/w/api.php?action=query&format=json&generator=search" +
                "&gsrsearch=${encodeQuery("${query.text} filetype:bitmap")}&gsrnamespace=6" +
                "&gsrlimit=${query.limit}&gsroffset=$offset&prop=imageinfo&iiprop=url%7Csize%7Cextmetadata"
        val response = transport.get(url, mapOf("Accept" to "application/json"), id)
        val root = parseBankJson(response.body, id)
        val pages = root.obj("query")?.obj("pages") ?: return emptyList()
        return pages.values.mapNotNull { pageElement ->
            val page = pageElement as? JsonObject ?: return@mapNotNull null
            val info = (page.array("imageinfo").firstOrNull() as? JsonObject) ?: return@mapNotNull null
            val downloadUrl = info.text("url")
            val title = page.text("title")
            if (downloadUrl.isBlank() || title.isBlank()) return@mapNotNull null
            val metadata = info.obj("extmetadata")
            val licenseName = metadata?.obj("LicenseShortName")?.text("value").orEmpty()
            val artist = stripHtml(metadata?.obj("Artist")?.text("value").orEmpty())
            StockImageCandidate(
                id = title,
                bank = this.id,
                title = title.removePrefix("File:"),
                author = artist,
                sourcePageUrl = info.text("descriptionurl"),
                downloadUrl = downloadUrl,
                width = info.int("width"),
                height = info.int("height"),
                license = ImageLicense.fromCode(licenseName),
                licenseUrl = metadata?.obj("LicenseUrl")?.text("value")?.ifBlank { null },
            )
        }
    }

    override fun download(candidate: StockImageCandidate): ByteArray = transport.downloadCandidate(candidate, id)
}
