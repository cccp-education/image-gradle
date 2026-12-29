package image.bank

import image.ImagePurpose

class ImageBankException(
    message: String,
    cause: Throwable? = null,
) : RuntimeException(message, cause)

data class ImageSourceQuery(
    val text: String,
    val purpose: ImagePurpose = ImagePurpose.OG_CARD,
    val language: String? = null,
    val limit: Int = 10,
) {
    init {
        require(text.isNotBlank()) { "text must not be blank" }
        require(limit > 0) { "limit must be positive: $limit" }
    }
}

data class StockImageCandidate(
    val id: String,
    val bank: String,
    val title: String,
    val author: String,
    val sourcePageUrl: String,
    val downloadUrl: String,
    val width: Int,
    val height: Int,
    val license: ImageLicense,
    val licenseUrl: String? = null,
    val authorProfileUrl: String? = null,
    val downloadLocationUrl: String? = null,
)

interface ImageBank {
    val id: String

    fun search(query: ImageSourceQuery): List<StockImageCandidate>

    fun download(candidate: StockImageCandidate): ByteArray
}

data class SourcedImage(
    val candidate: StockImageCandidate,
    val bytes: ByteArray,
) {
    fun attribution(): ImageAttribution =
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
