package image.bank

import image.ImagePurpose
import image.provider.ImageHttp
import kotlinx.serialization.json.JsonObject

public class UnsplashImageBank(
    private val accessKey: String,
    private val http: ImageHttp,
    private val config: ImageBanksConfig = ImageBanksConfig(),
    private val sleeper: (Long) -> Unit = { Thread.sleep(it) },
) : ImageBank {
    override val id: String = "unsplash"
    override val licensePolicy: LicensePolicy get() = LicensePolicy.unsplash()
    private val transport = ImageBankHttp(http, config.retryMaxAttempts, config.retryBaseDelayMillis, sleeper)
    private val baseUrl: String = config.unsplashBaseUrl.trimEnd('/')

    override fun search(query: ImageSourceQuery): List<StockImageCandidate> {
        val language = query.language?.takeIf { it.isNotBlank() } ?: config.unsplashLang
        val url =
            "$baseUrl/search/photos?query=${encodeQuery(query.text)}" +
                "&per_page=${query.limit}&page=${query.page}&orientation=${orientationFor(query.purpose)}" +
                "&content_filter=${encodeQuery(config.unsplashContentFilter)}" +
                "&order_by=${encodeQuery(config.unsplashOrderBy)}" +
                "&lang=${encodeQuery(language)}"
        val response = transport.get(url, authHeaders(), id)
        val root = parseBankJson(response.body, id)
        val dimensions = query.purpose.defaultDimensions
        return root.array("results").mapNotNull { element ->
            val photo = element as? JsonObject ?: return@mapNotNull null
            val photoId = photo.text("id")
            if (photoId.isBlank()) return@mapNotNull null
            val rawUrl =
                photo.obj("urls")?.text("raw").orEmpty().ifBlank {
                    photo.obj("urls")?.text("full").orEmpty()
                }
            if (rawUrl.isBlank()) return@mapNotNull null
            val links = photo.obj("links")
            val user = photo.obj("user")
            val pageUrl = links?.text("html").orEmpty().ifBlank { "https://unsplash.com/photos/$photoId" }
            StockImageCandidate(
                id = photoId,
                bank = this.id,
                title = photo.text("description").ifBlank { photo.text("alt_description") },
                author = user?.text("name").orEmpty(),
                sourcePageUrl = withUnsplashUtm(pageUrl, config.unsplashUtmSource),
                downloadUrl = withImgixParams(rawUrl, dimensions.width, dimensions.height),
                width = photo.int("width"),
                height = photo.int("height"),
                license = ImageLicense.ROYALTY_FREE,
                licenseUrl = "https://unsplash.com/license",
                authorProfileUrl = user?.obj("links")?.text("html")?.ifBlank { null },
                downloadLocationUrl =
                    links
                        ?.text("download_location")
                        ?.ifBlank { "$baseUrl/photos/$photoId/download" }
                        ?: "$baseUrl/photos/$photoId/download",
            )
        }
    }

    override fun download(candidate: StockImageCandidate): ByteArray {
        trackDownload(candidate)
        val response = transport.get(candidate.downloadUrl, emptyMap(), id)
        return verifiedImageBytes(response, id)
    }

    private fun trackDownload(candidate: StockImageCandidate) {
        val location =
            candidate.downloadLocationUrl?.takeIf { it.isNotBlank() }
                ?: "$baseUrl/photos/${candidate.id}/download"
        transport.get(location, authHeaders(), id)
    }

    private fun authHeaders(): Map<String, String> {
        val authorization = "Client-ID $accessKey"
        return mapOf("Authorization" to authorization, "Accept-Version" to "v1")
    }

    public companion object {
        /** Maps an image purpose to the Unsplash `orientation` search parameter. */
        public fun orientationFor(purpose: ImagePurpose): String =
            when (purpose) {
                ImagePurpose.OG_CARD, ImagePurpose.THUMBNAIL -> "landscape"
                ImagePurpose.ARTICLE -> "squarish"
            }

        /** Appends the imgix sizing parameters (`w`, `h`, `fit=crop`) to a raw URL. */
        public fun withImgixParams(
            url: String,
            width: Int,
            height: Int,
        ): String {
            val separator = if (url.contains('?')) '&' else '?'
            return "$url${separator}w=$width&h=$height&fit=crop"
        }

        /** Appends the Unsplash-recommended UTM tracking parameters to a page URL. */
        public fun withUnsplashUtm(
            url: String,
            utmSource: String,
        ): String {
            if (url.contains("utm_source=")) return url
            val source = utmSource.ifBlank { "cccp-education" }
            val separator = if (url.contains('?')) '&' else '?'
            return "$url${separator}utm_source=${encodeQuery(source)}&utm_medium=referral"
        }
    }
}
