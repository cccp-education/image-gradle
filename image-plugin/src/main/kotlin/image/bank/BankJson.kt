package image.bank

import image.provider.ImageHttpResponse
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import java.net.URLEncoder

internal val bankJson = Json { ignoreUnknownKeys = true }

internal fun encodeQuery(value: String): String = URLEncoder.encode(value, Charsets.UTF_8).replace("+", "%20")

internal fun JsonElement?.text(): String =
    when (this) {
        null, is JsonNull -> ""
        is JsonPrimitive -> content
        else -> ""
    }

internal fun JsonObject.text(key: String): String = this[key].text()

internal fun JsonObject.int(key: String): Int = text(key).toIntOrNull() ?: 0

internal fun JsonObject.array(key: String): List<JsonElement> = (this[key] as? JsonArray)?.toList().orEmpty()

internal fun JsonObject.obj(key: String): JsonObject? = this[key] as? JsonObject

internal fun parseBankJson(
    body: ByteArray,
    bank: String,
): JsonObject =
    runCatching { bankJson.parseToJsonElement(body.toString(Charsets.UTF_8)).jsonObject }
        .getOrNull()
        ?: throw ImageBankException("$bank returned invalid JSON")

internal fun verifiedImageBytes(
    response: ImageHttpResponse,
    bank: String,
    maxBytes: Long = DEFAULT_MAX_DOWNLOAD_BYTES,
): ByteArray {
    val contentType = response.contentType
    val isImage =
        contentType.startsWith("image/", ignoreCase = true) ||
            contentType.startsWith("application/octet-stream", ignoreCase = true)
    if (!isImage) throw ImageBankException("$bank download returned a non-image response")
    if (response.body.size.toLong() > maxBytes) {
        throw ImageBankException("$bank download exceeds max size ($maxBytes bytes)")
    }
    return response.body
}

internal fun downloadImage(
    transport: ImageBankHttp,
    url: String,
    bank: String,
): ByteArray = verifiedImageBytes(transport.get(url, emptyMap(), bank), bank)

internal fun ImageBankHttp.downloadCandidate(
    candidate: StockImageCandidate,
    bank: String,
): ByteArray = downloadImage(this, candidate.downloadUrl, bank)

internal fun stripHtml(value: String): String =
    value
        .replace(Regex("<[^>]*>"), " ")
        .replace(Regex("\\s+"), " ")
        .trim()
