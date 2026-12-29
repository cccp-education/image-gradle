package image.provider

import image.ImageProvider
import image.ProviderKeyPool

public object ImageProviderResolver {
    public fun resolve(
        config: ImageProvidersConfig,
        env: (String) -> String?,
        http: ImageHttp,
        sleeper: (Long) -> Unit = { Thread.sleep(it) },
    ): List<ImageProvider> {
        val ids =
            if (config.provider.trim().equals("auto", ignoreCase = true)) {
                config.providerOrder
            } else {
                listOf(config.provider)
            }
        return ids.mapNotNull { id -> build(id.trim(), config, env, http, sleeper) }
    }

    private fun build(
        id: String,
        config: ImageProvidersConfig,
        env: (String) -> String?,
        http: ImageHttp,
        sleeper: (Long) -> Unit,
    ): ImageProvider? =
        when (id) {
            "pollinations" -> PollinationsImageProvider(config.pollinationsModel, http, config.pollinationsBaseUrl)
            "huggingface" -> {
                val keys = ProviderKeyPool.fromEnv(config.huggingFaceTokenEnv, env)
                if (keys.isEmpty) {
                    null
                } else {
                    HuggingFaceImageProvider(keys, config.huggingFaceModel, http, config.huggingFaceBaseUrl)
                }
            }
            "qwen-image" -> {
                val keys = ProviderKeyPool.fromEnv(config.qwenApiKeyEnv, env)
                if (keys.isEmpty) {
                    null
                } else {
                    QwenImageProvider(keys, config.qwenModel, http, config.qwenBaseUrl)
                }
            }
            "cloudflare-flux" -> {
                val account = env(config.cloudflareAccountIdEnv).orEmpty()
                val tokens = ProviderKeyPool.fromEnv(config.cloudflareTokenEnv, env)
                if (account.isBlank() || tokens.isEmpty) {
                    null
                } else {
                    CloudflareFluxProvider(
                        account,
                        tokens,
                        config.cloudflareModel,
                        config.cloudflareSteps,
                        http,
                        config.cloudflareBaseUrl,
                    )
                }
            }
            "gemini" -> {
                val keys = ProviderKeyPool.fromEnv(config.geminiApiKeyEnv, env)
                if (keys.isEmpty) {
                    null
                } else {
                    GeminiImageProvider(keys, config.geminiModel, http, config.geminiBaseUrl)
                }
            }
            "fal" -> {
                val keys = ProviderKeyPool.fromEnv(config.falApiKeyEnv, env)
                if (keys.isEmpty) {
                    null
                } else {
                    FalImageProvider(
                        keys,
                        config.falModel,
                        http,
                        config.falBaseUrl,
                        config.downloadMaxAttempts,
                        config.downloadBackoffMillis,
                        sleeper,
                    )
                }
            }
            else -> null
        }
}
