package image.bank

import image.provider.HttpStatus
import image.provider.ImageHttp
import kotlinx.serialization.json.JsonObject

public class WikimediaCommonsImageBank(
    private val http: ImageHttp,
    private val baseUrl: String = "https://commons.wikimedia.org",
) : ImageBank {
    override val id: String = "wikimedia"

    override fun search(query: ImageSourceQuery): List<StockImageCandidate> {
        val url =
            "$baseUrl/w/api.php?action=query&format=json&generator=search" +
                "&gsrsearch=${encodeQuery(query.text)}&gsrnamespace=6&gsrlimit=${query.limit}" +
                "&prop=imageinfo&iiprop=url%7Csize%7Cextmetadata"
        val response = http.get(url, mapOf("Accept" to "application/json"))
        if (!HttpStatus.isSuccess(response.status)) {
            throw ImageBankException("wikimedia HTTP ${response.status}")
        }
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

    override fun download(candidate: StockImageCandidate): ByteArray = downloadImage(http, candidate.downloadUrl, id)
}
