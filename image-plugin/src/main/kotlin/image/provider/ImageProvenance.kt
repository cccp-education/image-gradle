package image.provider

import image.GenerationOutcome
import image.ImageAsset
import image.ImageBudget
import image.ImageCacheKey
import image.ImageProvider
import image.ImageRequest
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.io.File

/** Writes the provenance sidecar shared by single and batch generation tasks. */
internal object ImageProvenance {
    fun write(
        file: File,
        request: ImageRequest,
        asset: ImageAsset,
        providers: List<ImageProvider>,
        outcome: GenerationOutcome,
        budget: ImageBudget,
    ) {
        val resolved = providers.firstOrNull { it.id == asset.provider }
        val model = resolved?.model?.takeIf { it.isNotBlank() } ?: asset.provider
        val cacheKey = ImageCacheKey.forRequest(request, asset.provider, model)
        val json =
            buildJsonObject {
                put("provider", asset.provider)
                put("model", model)
                put("synthetic", true)
                put("costTier", resolved?.costTier?.name ?: "FREE")
                put("cacheKey", cacheKey)
                put("prompt", request.prompt)
                put("purpose", request.purpose.name)
                put("format", asset.format.name)
                put("width", asset.dimensions.width)
                put("height", asset.dimensions.height)
                put("seed", request.seed?.toString() ?: "")
                put("sizeBytes", asset.sizeBytes)
                put("budgetUsed", budget.usedCount)
                put("budgetRemaining", budget.remaining)
                put(
                    "attempts",
                    buildJsonArray {
                        outcome.attempts.forEach { attempt ->
                            add(
                                buildJsonObject {
                                    put("provider", attempt.provider)
                                    put("model", attempt.model)
                                    put("outcome", attempt.outcome)
                                    put("error", attempt.error ?: "")
                                },
                            )
                        }
                    },
                )
            }
        file.parentFile?.mkdirs()
        file.writeText(json.toString())
    }
}
