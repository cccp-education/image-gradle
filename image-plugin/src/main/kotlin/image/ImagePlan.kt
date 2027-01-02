package image

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** One entry of a batch image generation plan. */
@Serializable
public data class ImagePlanEntry(
    public val id: String,
    public val prompt: String,
    public val purpose: String? = null,
    public val format: String? = null,
    public val width: Int? = null,
    public val height: Int? = null,
    public val seed: Long? = null,
)

/** Parses and validates a JSON batch plan. */
public object ImagePlan {
    private val json = Json { ignoreUnknownKeys = true }
    private val idPattern = Regex("[A-Za-z0-9._-]+")

    public fun parse(text: String): List<ImagePlanEntry> {
        val entries =
            runCatching { json.decodeFromString<List<ImagePlanEntry>>(text) }.getOrElse {
                fail("invalid image plan JSON: ${it.message}", it)
            }
        if (entries.isEmpty()) fail("image plan must contain at least one entry")
        val ids = mutableSetOf<String>()
        entries.forEach { entry ->
            if (!idPattern.matches(entry.id)) {
                fail("invalid image plan id '${entry.id}': expected [A-Za-z0-9._-]+")
            }
            if (!ids.add(entry.id)) fail("duplicate image plan id '${entry.id}'")
            if (entry.prompt.isBlank()) fail("image plan entry '${entry.id}' has a blank prompt")
            if ((entry.width == null) != (entry.height == null)) {
                fail("image plan entry '${entry.id}' must set width and height together")
            }
            if (entry.width != null && (entry.width <= 0 || entry.height!! <= 0)) {
                fail("image plan entry '${entry.id}' dimensions must be positive")
            }
        }
        return entries
    }

    private fun fail(
        message: String,
        cause: Throwable? = null,
    ): Nothing = throw ImageGenerationException(message, cause)
}
