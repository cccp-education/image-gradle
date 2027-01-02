package image.bank

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put

/** Serialization and compliance validation of `.attribution.json` sidecars. */
public object AttributionSidecar {
    public fun serialize(attribution: ImageAttribution): String =
        buildJsonObject {
            put("bank", attribution.bank)
            put("candidateId", attribution.candidateId)
            put("title", attribution.title)
            put("author", attribution.author)
            put("license", attribution.license.name)
            put("licenseUrl", attribution.licenseUrl ?: "")
            put("sourcePageUrl", attribution.sourcePageUrl)
            put("downloadUrl", attribution.downloadUrl)
            put("authorProfileUrl", attribution.authorProfileUrl ?: "")
            put("downloadLocationUrl", attribution.downloadLocationUrl ?: "")
        }.toString()

    public fun parse(text: String): ImageAttribution? {
        val root = runCatching { Json.parseToJsonElement(text).jsonObject }.getOrNull()
        return root?.let { obj ->
            val license = ImageLicense.entries.firstOrNull { it.name == obj.string("license") }
            license?.let { resolved ->
                ImageAttribution(
                    bank = obj.string("bank"),
                    candidateId = obj.string("candidateId"),
                    title = obj.string("title"),
                    author = obj.string("author"),
                    license = resolved,
                    licenseUrl = obj.string("licenseUrl").ifBlank { null },
                    sourcePageUrl = obj.string("sourcePageUrl"),
                    downloadUrl = obj.string("downloadUrl"),
                    authorProfileUrl = obj.string("authorProfileUrl").ifBlank { null },
                    downloadLocationUrl = obj.string("downloadLocationUrl").ifBlank { null },
                )
            }
        }
    }

    /** Returns the list of missing/invalid compliance fields (empty when valid). */
    public fun validate(text: String): List<String> {
        val attribution = parse(text) ?: return listOf("invalid JSON or unknown licence")
        val issues = mutableListOf<String>()
        if (attribution.bank.isBlank()) issues += "missing bank"
        if (attribution.candidateId.isBlank()) issues += "missing candidateId"
        if (attribution.sourcePageUrl.isBlank()) issues += "missing sourcePageUrl"
        if (attribution.downloadUrl.isBlank()) issues += "missing downloadUrl"
        if (attribution.license.requiresAttribution) {
            if (attribution.author.isBlank()) issues += "missing author"
            if (attribution.licenseUrl == null) issues += "missing licenseUrl"
        }
        return issues
    }

    private fun JsonObject.string(key: String): String = (this[key] as? JsonPrimitive)?.content ?: ""
}
