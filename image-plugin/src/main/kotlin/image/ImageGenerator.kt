package image

import java.io.IOException

/** One provider attempt recorded during generation. */
public data class GenerationAttempt(
    public val provider: String,
    public val model: String,
    public val outcome: String,
    public val error: String? = null,
)

/** Generation result with the ordered provider attempts that led to it. */
public data class GenerationOutcome(
    public val asset: ImageAsset,
    public val attempts: List<GenerationAttempt>,
)

/** Tries the resolved providers in order, first success wins. */
public class ImageGenerator(
    private val providers: List<ImageProvider>,
    private val budget: ImageBudget? = null,
) {
    public fun generate(request: ImageRequest): ImageAsset = generateWithOutcome(request).asset

    public fun generateWithOutcome(request: ImageRequest): GenerationOutcome {
        if (providers.isEmpty()) throw ImageGenerationException("no image provider configured")
        val attempts = mutableListOf<GenerationAttempt>()
        for (provider in providers) {
            if (budget != null && !budget.tryConsume()) {
                attempts +=
                    GenerationAttempt(
                        provider = provider.id,
                        model = provider.model,
                        outcome = "budget-exhausted",
                        error = "daily image budget exhausted",
                    )
                break
            }
            try {
                val asset = provider.generate(request)
                attempts += GenerationAttempt(provider.id, provider.model, "success")
                return GenerationOutcome(asset, attempts)
            } catch (e: ImageGenerationException) {
                attempts +=
                    GenerationAttempt(
                        provider.id,
                        provider.model,
                        "failure",
                        e.message ?: e::class.simpleName,
                    )
            } catch (e: IOException) {
                attempts +=
                    GenerationAttempt(
                        provider.id,
                        provider.model,
                        "failure",
                        e.message ?: "I/O error",
                    )
            }
        }
        val failures = attempts.filter { it.error != null }.joinToString("; ") { "${it.provider}: ${it.error}" }
        throw ImageGenerationException("all image providers failed: $failures")
    }
}
