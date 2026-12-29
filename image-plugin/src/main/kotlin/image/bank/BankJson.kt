package image.bank

import image.provider.HttpStatus
import image.provider.ImageHttp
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

internal fun downloadImage(
    http: ImageHttp,
    url: String,
    bank: String,
): ByteArray {
    val response = http.get(url)
    if (!HttpStatus.isSuccess(response.status)) {
        throw ImageBankException("$bank download HTTP ${response.status}")
    }
    return response.body
}

internal fun stripHtml(value: String): String =
    value
        .replace(Regex("<[^>]*>"), " ")
        .replace(Regex("\\s+"), " ")
        .trim()
