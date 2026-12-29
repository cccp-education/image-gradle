package image.bank

import image.provider.HttpStatus
import image.provider.ImageHttp
import kotlinx.serialization.json.JsonObject

class UnsplashImageBank(
    private val accessKey: String,
    private val http: ImageHttp,
    private val baseUrl: String = "https://api.unsplash.com",
) : ImageBank {
    override val id: String = "unsplash"

    override fun search(query: ImageSourceQuery): List<StockImageCandidate> {
        val url = "$baseUrl/search/photos?query=${encodeQuery(query.text)}&per_page=${query.limit}"
        val response =
            http.get(
                url,
                mapOf("Authorization" to "Client-ID $accessKey", "Accept-Version" to "v1"),
            )
        if (!HttpStatus.isSuccess(response.status)) {
            throw ImageBankException("unsplash HTTP ${response.status}")
        }
        val root = parseBankJson(response.body, id)
        return root.array("results").mapNotNull { element ->
            val photo = element as? JsonObject ?: return@mapNotNull null
            val downloadUrl =
                photo.obj("urls")?.text("raw").orEmpty().ifBlank {
                    photo.obj("urls")?.text("full").orEmpty()
                }
            if (downloadUrl.isBlank()) return@mapNotNull null
            StockImageCandidate(
                id = photo.text("id"),
                bank = this.id,
                title = photo.text("description").ifBlank { photo.text("alt_description") },
                author = photo.obj("user")?.text("name").orEmpty(),
                sourcePageUrl = photo.obj("links")?.text("html").orEmpty(),
                downloadUrl = downloadUrl,
                width = photo.int("width"),
                height = photo.int("height"),
                license = ImageLicense.ROYALTY_FREE,
                licenseUrl = "https://unsplash.com/license",
            )
        }
    }

    override fun download(candidate: StockImageCandidate): ByteArray = downloadImage(http, candidate.downloadUrl, id)
}
