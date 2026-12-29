package image

/** Tries the resolved providers in order, first success wins. */
class ImageGenerator(
    private val providers: List<ImageProvider>,
    private val budget: ImageBudget? = null,
) {
    fun generate(request: ImageRequest): ImageAsset {
        if (providers.isEmpty()) throw ImageGenerationException("no image provider configured")
        val failures = mutableListOf<String>()
        for (provider in providers) {
            if (budget != null && !budget.tryConsume()) {
                failures += "${provider.id}: daily image budget exhausted"
                break
            }
            try {
                return provider.generate(request)
            } catch (e: Exception) {
                failures += "${provider.id}: ${e.message ?: e::class.simpleName}"
            }
        }
        throw ImageGenerationException("all image providers failed: ${failures.joinToString("; ")}")
    }
}
