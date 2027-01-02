package image.provider

public val DEFAULT_IMAGE_PROVIDER_ORDER: List<String> =
    listOf("pollinations", "huggingface", "qwen-image", "cloudflare-flux", "gemini", "fal")

public data class ImageProvidersConfig(
    public val provider: String = "auto",
    public val providerOrder: List<String> = DEFAULT_IMAGE_PROVIDER_ORDER,
    public val dailyImageBudget: Int = 100,
    public val models: Map<String, String> = emptyMap(),
    public val baseUrls: Map<String, String> = emptyMap(),
    public val allowPaid: Boolean = true,
    public val cloudflareAccountIdEnv: String = "CLOUDFLARE_ACCOUNT_ID",
    public val cloudflareTokenEnv: String = "CLOUDFLARE_API_TOKEN",
    public val cloudflareModel: String = "@cf/black-forest-labs/flux-1-schnell",
    public val cloudflareSteps: Int = 4,
    public val cloudflareBaseUrl: String = "https://api.cloudflare.com/client/v4",
    public val huggingFaceTokenEnv: String = "HF_TOKEN",
    public val huggingFaceModel: String = "black-forest-labs/FLUX.1-schnell",
    public val huggingFaceBaseUrl: String = "https://api-inference.huggingface.co/models",
    public val qwenApiKeyEnv: String = "QWEN_API_KEY",
    public val qwenModel: String = "Qwen/Qwen-Image",
    public val qwenBaseUrl: String = "https://api-inference.huggingface.co/models",
    public val geminiApiKeyEnv: String = "GEMINI_API_KEY",
    public val geminiModel: String = "gemini-2.5-flash-image",
    public val geminiBaseUrl: String = "https://generativelanguage.googleapis.com/v1beta",
    public val pollinationsModel: String = "flux",
    public val pollinationsBaseUrl: String = "https://image.pollinations.ai",
    public val falApiKeyEnv: String = "FAL_KEY",
    public val falModel: String = "fal-ai/flux/schnell",
    public val falBaseUrl: String = "https://fal.run",
    public val downloadMaxAttempts: Int = 3,
    public val downloadBackoffMillis: Long = 250L,
)

internal const val PROVIDER_ENV_HUGGINGFACE: String = "huggingface"
internal const val PROVIDER_ENV_QWEN: String = "qwen-image"
internal const val PROVIDER_ENV_CLOUDFLARE_TOKEN: String = "cloudflare-flux"
internal const val PROVIDER_ENV_CLOUDFLARE_ACCOUNT: String = "cloudflare-flux-account"
internal const val PROVIDER_ENV_GEMINI: String = "gemini"
internal const val PROVIDER_ENV_FAL: String = "fal"

internal fun ImageProvidersConfig.withEnvOverrides(overrides: Map<String, String>): ImageProvidersConfig {
    val normalized = overrides.mapValues { it.value.trim() }.filterValues { it.isNotBlank() }
    if (normalized.isEmpty()) return this
    return copy(
        huggingFaceTokenEnv = normalized[PROVIDER_ENV_HUGGINGFACE] ?: huggingFaceTokenEnv,
        qwenApiKeyEnv = normalized[PROVIDER_ENV_QWEN] ?: qwenApiKeyEnv,
        cloudflareTokenEnv = normalized[PROVIDER_ENV_CLOUDFLARE_TOKEN] ?: cloudflareTokenEnv,
        cloudflareAccountIdEnv = normalized[PROVIDER_ENV_CLOUDFLARE_ACCOUNT] ?: cloudflareAccountIdEnv,
        geminiApiKeyEnv = normalized[PROVIDER_ENV_GEMINI] ?: geminiApiKeyEnv,
        falApiKeyEnv = normalized[PROVIDER_ENV_FAL] ?: falApiKeyEnv,
    )
}
