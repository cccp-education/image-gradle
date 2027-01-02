package image.bank

import image.ImagePurpose

public class ImageBankException(
    message: String,
    cause: Throwable? = null,
) : RuntimeException(message, cause)

public data class ImageSourceQuery(
    public val text: String,
    public val purpose: ImagePurpose = ImagePurpose.OG_CARD,
    public val language: String? = null,
    public val limit: Int = 10,
    public val page: Int = 1,
    public val minWidth: Int = 0,
    public val minHeight: Int = 0,
) {
    init {
        require(text.isNotBlank()) { "text must not be blank" }
        require(limit > 0) { "limit must be positive: $limit" }
        require(page > 0) { "page must be positive: $page" }
        require(minWidth >= 0) { "minWidth must not be negative: $minWidth" }
        require(minHeight >= 0) { "minHeight must not be negative: $minHeight" }
    }
}

public data class StockImageCandidate(
    public val id: String,
    public val bank: String,
    public val title: String,
    public val author: String,
    public val sourcePageUrl: String,
    public val downloadUrl: String,
    public val width: Int,
    public val height: Int,
    public val license: ImageLicense,
    public val licenseUrl: String? = null,
    public val authorProfileUrl: String? = null,
    public val downloadLocationUrl: String? = null,
)

public interface ImageBank {
    public val id: String

    /** Additional licence policy required by this bank (neutral by default). */
    public val licensePolicy: LicensePolicy get() = LicensePolicy().neutral()

    public fun search(query: ImageSourceQuery): List<StockImageCandidate>

    public fun download(candidate: StockImageCandidate): ByteArray
}

public data class SourcedImage(
    public val candidate: StockImageCandidate,
    public val bytes: ByteArray,
) {
    public fun attribution(): ImageAttribution =
        ImageAttribution(
            bank = candidate.bank,
            candidateId = candidate.id,
            title = candidate.title,
            author = candidate.author,
            license = candidate.license,
            licenseUrl = candidate.licenseUrl,
            sourcePageUrl = candidate.sourcePageUrl,
            downloadUrl = candidate.downloadUrl,
            authorProfileUrl = candidate.authorProfileUrl,
            downloadLocationUrl = candidate.downloadLocationUrl,
        )
}
