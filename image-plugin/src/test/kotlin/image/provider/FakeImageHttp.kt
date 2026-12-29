package image.provider

class FakeImageHttp : ImageHttp {
    data class RecordedRequest(
        val method: String,
        val url: String,
        val headers: Map<String, String>,
        val body: String?,
    )

    private val queue = ArrayDeque<() -> ImageHttpResponse>()
    val requests = mutableListOf<RecordedRequest>()

    fun enqueue(response: ImageHttpResponse) {
        queue.addLast { response }
    }

    fun enqueueFailure(error: Exception) {
        queue.addLast { throw error }
    }

    private fun next(
        method: String,
        url: String,
        headers: Map<String, String>,
        body: String?,
    ): ImageHttpResponse {
        requests += RecordedRequest(method, url, headers, body)
        val action = queue.removeFirstOrNull() ?: error("unexpected HTTP call: $method $url")
        return action()
    }

    override fun get(
        url: String,
        headers: Map<String, String>,
    ): ImageHttpResponse = next("GET", url, headers, null)

    override fun postJson(
        url: String,
        headers: Map<String, String>,
        body: String,
    ): ImageHttpResponse = next("POST", url, headers, body)
}

fun imageResponse(
    bytes: ByteArray = byteArrayOf(1, 2, 3),
    contentType: String = "image/png",
    status: Int = 200,
    headers: Map<String, String> = emptyMap(),
): ImageHttpResponse = ImageHttpResponse(status, bytes, contentType, headers)

fun jsonResponse(
    body: String,
    status: Int = 200,
    contentType: String = "application/json",
    headers: Map<String, String> = emptyMap(),
): ImageHttpResponse = ImageHttpResponse(status, body.toByteArray(Charsets.UTF_8), contentType, headers)
