package image.bank

public val DEFAULT_IMAGE_BANK_ORDER: List<String> =
    listOf("openverse", "wikimedia", "unsplash", "pexels", "pixabay")

public data class ImageBanksConfig(
    public val bank: String = "auto",
    public val bankOrder: List<String> = DEFAULT_IMAGE_BANK_ORDER,
    public val licensePolicy: LicensePolicy = LicensePolicy(),
    public val unsplashAccessKeyEnv: String = "UNSPLASH_ACCESS_KEY",
    public val pexelsApiKeyEnv: String = "PEXELS_API_KEY",
    public val pixabayApiKeyEnv: String = "PIXABAY_API_KEY",
    public val unsplashBaseUrl: String = "https://api.unsplash.com",
    public val unsplashUtmSource: String = "cccp-education",
    public val unsplashOrderBy: String = "relevant",
    public val unsplashContentFilter: String = "high",
    public val unsplashLang: String = "en",
    public val pexelsBaseUrl: String = "https://api.pexels.com",
    public val pixabayBaseUrl: String = "https://pixabay.com",
    public val openverseBaseUrl: String = "https://api.openverse.org",
    public val wikimediaBaseUrl: String = "https://commons.wikimedia.org",
    public val baseUrls: Map<String, String> = emptyMap(),
    public val retryMaxAttempts: Int = DEFAULT_RETRY_MAX_ATTEMPTS,
    public val retryBaseDelayMillis: Long = DEFAULT_RETRY_BASE_DELAY_MILLIS,
) {
    init {
        require(retryMaxAttempts > 0) { "retryMaxAttempts must be positive: $retryMaxAttempts" }
        require(retryBaseDelayMillis >= 0) { "retryBaseDelayMillis must not be negative: $retryBaseDelayMillis" }
    }
}

internal const val BANK_ENV_UNSPLASH: String = "unsplash"
internal const val BANK_ENV_PEXELS: String = "pexels"
internal const val BANK_ENV_PIXABAY: String = "pixabay"

internal fun ImageBanksConfig.withEnvOverrides(overrides: Map<String, String>): ImageBanksConfig {
    val normalized = overrides.mapValues { it.value.trim() }.filterValues { it.isNotBlank() }
    if (normalized.isEmpty()) return this
    return copy(
        unsplashAccessKeyEnv = normalized[BANK_ENV_UNSPLASH] ?: unsplashAccessKeyEnv,
        pexelsApiKeyEnv = normalized[BANK_ENV_PEXELS] ?: pexelsApiKeyEnv,
        pixabayApiKeyEnv = normalized[BANK_ENV_PIXABAY] ?: pixabayApiKeyEnv,
    )
}
