package image.provider

import image.ImageProvider
import image.ProviderKeyPool

private val PAID_PROVIDERS: Set<String> = setOf("fal")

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
    ): ImageProvider? {
        if (id in PAID_PROVIDERS && !config.allowPaid) return null
        return when (id) {
            "pollinations" -> pollinations(config, http)
            "huggingface" -> huggingFace(config, env, http)
            "qwen-image" -> qwen(config, env, http)
            "cloudflare-flux" -> cloudflare(config, env, http)
            "gemini" -> gemini(config, env, http)
            "fal" -> fal(config, env, http, sleeper)
            else -> null
        }
    }

    private fun model(
        config: ImageProvidersConfig,
        id: String,
        default: String,
    ): String = config.models[id] ?: default

    private fun baseUrl(
        config: ImageProvidersConfig,
        id: String,
        default: String,
    ): String = config.baseUrls[id] ?: default

    private fun pollinations(
        config: ImageProvidersConfig,
        http: ImageHttp,
    ): ImageProvider =
        PollinationsImageProvider(
            model(config, "pollinations", config.pollinationsModel),
            http,
            baseUrl(config, "pollinations", config.pollinationsBaseUrl),
        )

    private fun huggingFace(
        config: ImageProvidersConfig,
        env: (String) -> String?,
        http: ImageHttp,
    ): ImageProvider? {
        val keys = ProviderKeyPool.fromEnv(config.huggingFaceTokenEnv, env)
        if (keys.isEmpty) return null
        return HuggingFaceImageProvider(
            keys,
            model(config, "huggingface", config.huggingFaceModel),
            http,
            baseUrl(config, "huggingface", config.huggingFaceBaseUrl),
        )
    }

    private fun qwen(
        config: ImageProvidersConfig,
        env: (String) -> String?,
        http: ImageHttp,
    ): ImageProvider? {
        val keys = ProviderKeyPool.fromEnv(config.qwenApiKeyEnv, env)
        if (keys.isEmpty) return null
        return QwenImageProvider(
            keys,
            model(config, "qwen-image", config.qwenModel),
            http,
            baseUrl(config, "qwen-image", config.qwenBaseUrl),
        )
    }

    private fun cloudflare(
        config: ImageProvidersConfig,
        env: (String) -> String?,
        http: ImageHttp,
    ): ImageProvider? {
        val account = env(config.cloudflareAccountIdEnv).orEmpty()
        val tokens = ProviderKeyPool.fromEnv(config.cloudflareTokenEnv, env)
        if (account.isBlank() || tokens.isEmpty) return null
        return CloudflareFluxProvider(
            account,
            tokens,
            model(config, "cloudflare-flux", config.cloudflareModel),
            config.cloudflareSteps,
            http,
            baseUrl(config, "cloudflare-flux", config.cloudflareBaseUrl),
        )
    }

    private fun gemini(
        config: ImageProvidersConfig,
        env: (String) -> String?,
        http: ImageHttp,
    ): ImageProvider? {
        val keys = ProviderKeyPool.fromEnv(config.geminiApiKeyEnv, env)
        if (keys.isEmpty) return null
        return GeminiImageProvider(
            keys,
            model(config, "gemini", config.geminiModel),
            http,
            baseUrl(config, "gemini", config.geminiBaseUrl),
        )
    }

    private fun fal(
        config: ImageProvidersConfig,
        env: (String) -> String?,
        http: ImageHttp,
        sleeper: (Long) -> Unit,
    ): ImageProvider? {
        val keys = ProviderKeyPool.fromEnv(config.falApiKeyEnv, env)
        if (keys.isEmpty) return null
        return FalImageProvider(
            keys,
            model(config, "fal", config.falModel),
            http,
            baseUrl(config, "fal", config.falBaseUrl),
            config.downloadMaxAttempts,
            config.downloadBackoffMillis,
            sleeper,
        )
    }
}
