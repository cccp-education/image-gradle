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
                val candidate =
                    bank
                        .search(query)
                        .firstOrNull {
                            policy.allows(it.license) &&
                                attributionComplete(it) &&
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

    private fun attributionComplete(candidate: StockImageCandidate): Boolean {
        if (!policy.requiresAttribution(candidate.license)) return true
        return candidate.author.isNotBlank() && candidate.sourcePageUrl.isNotBlank()
    }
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
            "openverse" -> OpenverseImageBank(http, config.openverseBaseUrl)
            "wikimedia" -> WikimediaCommonsImageBank(http, config.wikimediaBaseUrl)
            "unsplash" -> {
                val key = env(config.unsplashAccessKeyEnv).orEmpty()
                if (key.isBlank()) null else UnsplashImageBank(key, http, config)
            }
            "pexels" -> {
                val key = env(config.pexelsApiKeyEnv).orEmpty()
                if (key.isBlank()) null else PexelsImageBank(key, http, config.pexelsBaseUrl)
            }
            "pixabay" -> {
                val key = env(config.pixabayApiKeyEnv).orEmpty()
                if (key.isBlank()) null else PixabayImageBank(key, http, config.pixabayBaseUrl)
            }
            else -> null
        }
}
