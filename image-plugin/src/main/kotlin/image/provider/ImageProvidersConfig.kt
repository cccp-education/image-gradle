package image.provider

val DEFAULT_IMAGE_PROVIDER_ORDER: List<String> =
    listOf("pollinations", "huggingface", "qwen-image", "cloudflare-flux", "gemini", "fal")

data class ImageProvidersConfig(
    val provider: String = "auto",
    val providerOrder: List<String> = DEFAULT_IMAGE_PROVIDER_ORDER,
    val dailyImageBudget: Int = 100,
    val cloudflareAccountIdEnv: String = "CLOUDFLARE_ACCOUNT_ID",
    val cloudflareTokenEnv: String = "CLOUDFLARE_API_TOKEN",
    val cloudflareModel: String = "@cf/black-forest-labs/flux-1-schnell",
    val cloudflareSteps: Int = 4,
    val cloudflareBaseUrl: String = "https://api.cloudflare.com/client/v4",
    val huggingFaceTokenEnv: String = "HF_TOKEN",
    val huggingFaceModel: String = "black-forest-labs/FLUX.1-schnell",
    val huggingFaceBaseUrl: String = "https://api-inference.huggingface.co/models",
    val qwenApiKeyEnv: String = "QWEN_API_KEY",
    val qwenModel: String = "Qwen/Qwen-Image",
    val qwenBaseUrl: String = "https://api-inference.huggingface.co/models",
    val geminiApiKeyEnv: String = "GEMINI_API_KEY",
    val geminiModel: String = "gemini-2.5-flash-image",
    val geminiBaseUrl: String = "https://generativelanguage.googleapis.com/v1beta",
    val pollinationsModel: String = "flux",
    val pollinationsBaseUrl: String = "https://image.pollinations.ai",
    val falApiKeyEnv: String = "FAL_KEY",
    val falModel: String = "fal-ai/flux/schnell",
    val falBaseUrl: String = "https://fal.run",
    val downloadMaxAttempts: Int = 3,
    val downloadBackoffMillis: Long = 250L,
)
