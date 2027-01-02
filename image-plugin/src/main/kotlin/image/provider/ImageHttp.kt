package image.provider

import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration

internal object HttpStatus {
    const val SUCCESS_MIN = 200
    const val SUCCESS_MAX = 299
    const val TOO_MANY_REQUESTS = 429
    const val SERVER_ERROR_MIN = 500
    const val SERVER_ERROR_MAX = 599

    fun isSuccess(status: Int): Boolean = status in SUCCESS_MIN..SUCCESS_MAX
}

public data class ImageHttpResponse(
    public val status: Int,
    public val body: ByteArray,
    public val contentType: String,
    public val headers: Map<String, String> = emptyMap(),
)

public fun ImageHttpResponse.header(name: String): String? {
    val entry = headers.entries.firstOrNull { it.key.equals(name, ignoreCase = true) }
    return entry?.value
}

public interface ImageHttp {
    public fun get(
        url: String,
        headers: Map<String, String> = emptyMap(),
    ): ImageHttpResponse

    public fun postJson(
        url: String,
        headers: Map<String, String> = emptyMap(),
        body: String,
    ): ImageHttpResponse
}

public class JavaImageHttp(
    timeoutSeconds: Long = 60,
) : ImageHttp {
    private val client =
        HttpClient
            .newBuilder()
            .connectTimeout(Duration.ofSeconds(timeoutSeconds))
            .build()
    private val timeout = Duration.ofSeconds(timeoutSeconds)

    override fun get(
        url: String,
        headers: Map<String, String>,
    ): ImageHttpResponse =
        send(
            HttpRequest
                .newBuilder(requireHttpUri(url))
                .timeout(timeout)
                .GET(),
            headers,
        )

    override fun postJson(
        url: String,
        headers: Map<String, String>,
        body: String,
    ): ImageHttpResponse =
        send(
            HttpRequest
                .newBuilder(requireHttpUri(url))
                .timeout(timeout)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body, Charsets.UTF_8)),
            headers,
        )

    private fun requireHttpUri(url: String): URI {
        val uri = URI.create(url)
        val scheme = uri.scheme?.lowercase()
        require(scheme == "http" || scheme == "https") { "unsupported URL scheme: $scheme" }
        return uri
    }

    private fun send(
        builder: HttpRequest.Builder,
        headers: Map<String, String>,
    ): ImageHttpResponse {
        headers.forEach { (key, value) -> builder.header(key, value) }
        val response = client.send(builder.build(), HttpResponse.BodyHandlers.ofByteArray())
        return ImageHttpResponse(
            status = response.statusCode(),
            body = response.body(),
            contentType = response.headers().firstValue("content-type").orElse(""),
            headers = response.headers().map().mapValues { (_, values) -> values.joinToString(",") },
        )
    }
}
