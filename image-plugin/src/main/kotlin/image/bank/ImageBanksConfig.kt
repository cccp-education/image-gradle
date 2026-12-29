package image.bank

val DEFAULT_IMAGE_BANK_ORDER: List<String> =
    listOf("openverse", "wikimedia", "unsplash", "pexels", "pixabay")

data class ImageBanksConfig(
    val bank: String = "auto",
    val bankOrder: List<String> = DEFAULT_IMAGE_BANK_ORDER,
    val licensePolicy: LicensePolicy = LicensePolicy(),
    val unsplashAccessKeyEnv: String = "UNSPLASH_ACCESS_KEY",
    val pexelsApiKeyEnv: String = "PEXELS_API_KEY",
    val pixabayApiKeyEnv: String = "PIXABAY_API_KEY",
    val unsplashBaseUrl: String = "https://api.unsplash.com",
    val unsplashUtmSource: String = "cccp-education",
    val unsplashOrderBy: String = "relevant",
    val unsplashContentFilter: String = "high",
    val unsplashLang: String = "en",
    val pexelsBaseUrl: String = "https://api.pexels.com",
    val pixabayBaseUrl: String = "https://pixabay.com",
    val openverseBaseUrl: String = "https://api.openverse.org",
    val wikimediaBaseUrl: String = "https://commons.wikimedia.org",
    val retryMaxAttempts: Int = DEFAULT_RETRY_MAX_ATTEMPTS,
    val retryBaseDelayMillis: Long = DEFAULT_RETRY_BASE_DELAY_MILLIS,
) {
    init {
        require(retryMaxAttempts > 0) { "retryMaxAttempts must be positive: $retryMaxAttempts" }
        require(retryBaseDelayMillis >= 0) { "retryBaseDelayMillis must not be negative: $retryBaseDelayMillis" }
    }
}
