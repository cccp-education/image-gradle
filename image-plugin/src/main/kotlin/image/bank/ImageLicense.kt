package image.bank

public enum class ImageLicense(
    public val requiresAttribution: Boolean,
    public val commercialAllowed: Boolean,
    public val allowsDerivatives: Boolean = true,
) {
    CC0(false, true),
    PUBLIC_DOMAIN(false, true),
    ROYALTY_FREE(false, true),
    CC_BY(true, true),
    CC_BY_SA(true, true),
    CC_BY_NC(true, false),
    CC_BY_ND(true, true, allowsDerivatives = false),
    OTHER(true, false),
    ;

    public companion object {
        public fun fromCode(raw: String?): ImageLicense {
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

public data class LicensePolicy(
    public val commercialUse: Boolean = true,
    public val attributionAllowed: Boolean = true,
    public val attributionRequired: Boolean = false,
    public val allowNoDerivatives: Boolean = false,
) {
    public fun allows(license: ImageLicense): Boolean =
        license != ImageLicense.OTHER &&
            (!commercialUse || license.commercialAllowed) &&
            (attributionAllowed || !requiresAttribution(license)) &&
            (allowNoDerivatives || license.allowsDerivatives)

    public fun requiresAttribution(license: ImageLicense): Boolean = attributionRequired || license.requiresAttribution

    /** The neutral policy a bank adds when it has no specific requirement. */
    public fun neutral(): LicensePolicy = LicensePolicy(allowNoDerivatives = true)

    /** Combines this global policy with the stricter [bankPolicy]. */
    public fun mergedWith(bankPolicy: LicensePolicy): LicensePolicy =
        LicensePolicy(
            commercialUse = commercialUse && bankPolicy.commercialUse,
            attributionAllowed = attributionAllowed && bankPolicy.attributionAllowed,
            attributionRequired = attributionRequired || bankPolicy.attributionRequired,
            allowNoDerivatives = allowNoDerivatives && bankPolicy.allowNoDerivatives,
        )

    public companion object {
        /** Unsplash guidelines: commercial use allowed, credit required in practice. */
        public fun unsplash(): LicensePolicy = LicensePolicy(attributionRequired = true)
    }
}

public data class ImageAttribution(
    public val bank: String,
    public val candidateId: String,
    public val title: String,
    public val author: String,
    public val license: ImageLicense,
    public val licenseUrl: String?,
    public val sourcePageUrl: String,
    public val downloadUrl: String,
    public val authorProfileUrl: String? = null,
    public val downloadLocationUrl: String? = null,
)
