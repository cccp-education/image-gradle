package image.bank

enum class ImageLicense(
    val requiresAttribution: Boolean,
    val commercialAllowed: Boolean,
) {
    CC0(false, true),
    PUBLIC_DOMAIN(false, true),
    ROYALTY_FREE(false, true),
    CC_BY(true, true),
    CC_BY_SA(true, true),
    CC_BY_NC(true, false),
    CC_BY_ND(true, true),
    OTHER(true, false),
    ;

    companion object {
        fun fromCode(raw: String?): ImageLicense {
            val value =
                raw
                    .orEmpty()
                    .trim()
                    .lowercase()
                    .replace("_", "-")
                    .replace(" ", "-")
            return when {
                value.contains("cc0") -> CC0
                value.contains("public-domain") || value == "pdm" || value == "pd" -> PUBLIC_DOMAIN
                value.contains("by-sa") -> CC_BY_SA
                value.contains("by-nd") -> CC_BY_ND
                value.contains("by-nc") -> CC_BY_NC
                value == "by" || value.startsWith("cc-by") -> CC_BY
                value.contains("royalty") || value.contains("unsplash") -> ROYALTY_FREE
                else -> OTHER
            }
        }
    }
}

data class LicensePolicy(
    val commercialUse: Boolean = true,
    val attributionAllowed: Boolean = true,
    val attributionRequired: Boolean = false,
) {
    fun allows(license: ImageLicense): Boolean =
        license != ImageLicense.OTHER &&
            (!commercialUse || license.commercialAllowed) &&
            (attributionAllowed || !requiresAttribution(license))

    fun requiresAttribution(license: ImageLicense): Boolean = attributionRequired || license.requiresAttribution

    companion object {
        /** Unsplash guidelines: commercial use allowed, credit required in practice. */
        fun unsplash(): LicensePolicy = LicensePolicy(attributionRequired = true)
    }
}

data class ImageAttribution(
    val bank: String,
    val candidateId: String,
    val title: String,
    val author: String,
    val license: ImageLicense,
    val licenseUrl: String?,
    val sourcePageUrl: String,
    val downloadUrl: String,
    val authorProfileUrl: String? = null,
    val downloadLocationUrl: String? = null,
)
