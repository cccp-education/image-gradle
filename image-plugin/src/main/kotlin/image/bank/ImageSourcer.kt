package image.bank

import image.provider.ImageHttp

public class ImageSourcer(
    private val banks: List<ImageBank>,
    private val policy: LicensePolicy = LicensePolicy(),
) {
    public fun source(query: ImageSourceQuery): SourcedImage {
        if (banks.isEmpty()) throw ImageBankException("no image bank configured")
        val failures = mutableListOf<String>()
        for (bank in banks) {
            try {
                val effective = policy.mergedWith(bank.licensePolicy)
                val candidate =
                    bank
                        .search(query)
                        .firstOrNull {
                            effective.allows(it.license) &&
                                attributionComplete(it, effective) &&
                                meetsMinimumResolution(it, query) &&
                                it.downloadUrl.isNotBlank()
                        }
                if (candidate == null) {
                    failures += "${bank.id}: no candidate"
                    continue
                }
                val bytes = bank.download(candidate)
                return SourcedImage(candidate, bytes)
            } catch (e: ImageBankException) {
                failures += "${bank.id}: ${e.message ?: "error"}"
            }
        }
        throw ImageBankException("no image found: ${failures.joinToString("; ")}")
    }

    private fun attributionComplete(
        candidate: StockImageCandidate,
        effective: LicensePolicy,
    ): Boolean {
        if (!effective.requiresAttribution(candidate.license)) return true
        return candidate.author.isNotBlank() && candidate.sourcePageUrl.isNotBlank()
    }

    private fun meetsMinimumResolution(
        candidate: StockImageCandidate,
        query: ImageSourceQuery,
    ): Boolean = candidate.width >= query.minWidth && candidate.height >= query.minHeight
}

public class ImageBankResolver(
    private val config: ImageBanksConfig,
    private val env: (String) -> String?,
    private val http: ImageHttp,
) {
    public fun resolve(): List<ImageBank> {
        val ids =
            if (config.bank.trim().equals("auto", ignoreCase = true)) {
                config.bankOrder
            } else {
                listOf(config.bank)
            }
        return ids.mapNotNull { id -> build(id.trim()) }
    }

    private fun build(id: String): ImageBank? =
        when (id) {
            "openverse" -> openverse()
            "wikimedia" -> wikimedia()
            "unsplash" -> unsplash()
            "pexels" -> pexels()
            "pixabay" -> pixabay()
            else -> null
        }

    private fun baseUrl(
        id: String,
        default: String,
    ): String = config.baseUrls[id] ?: default

    private fun openverse(): ImageBank =
        OpenverseImageBank(
            http,
            baseUrl("openverse", config.openverseBaseUrl),
            config.retryMaxAttempts,
            config.retryBaseDelayMillis,
        )

    private fun wikimedia(): ImageBank =
        WikimediaCommonsImageBank(
            http,
            baseUrl("wikimedia", config.wikimediaBaseUrl),
            config.retryMaxAttempts,
            config.retryBaseDelayMillis,
        )

    private fun unsplash(): ImageBank? {
        val key = env(config.unsplashAccessKeyEnv).orEmpty()
        if (key.isBlank()) return null
        return UnsplashImageBank(
            key,
            http,
            config.copy(unsplashBaseUrl = baseUrl("unsplash", config.unsplashBaseUrl)),
        )
    }

    private fun pexels(): ImageBank? {
        val key = env(config.pexelsApiKeyEnv).orEmpty()
        if (key.isBlank()) return null
        return PexelsImageBank(
            key,
            http,
            baseUrl("pexels", config.pexelsBaseUrl),
            config.retryMaxAttempts,
            config.retryBaseDelayMillis,
        )
    }

    private fun pixabay(): ImageBank? {
        val key = env(config.pixabayApiKeyEnv).orEmpty()
        if (key.isBlank()) return null
        return PixabayImageBank(
            key,
            http,
            baseUrl("pixabay", config.pixabayBaseUrl),
            config.retryMaxAttempts,
            config.retryBaseDelayMillis,
        )
    }
}
