package image

import java.security.MessageDigest

/** Content-addressed cache key for a generation request against a resolved provider. */
public object ImageCacheKey {
    public fun sha256(vararg values: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        values.forEach {
            digest.update(it.toByteArray(Charsets.UTF_8))
            digest.update(0.toByte())
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    public fun forRequest(
        request: ImageRequest,
        providerId: String,
        model: String,
    ): String {
        require(providerId.isNotBlank()) { "providerId must not be blank" }
        require(model.isNotBlank()) { "model must not be blank" }
        return sha256(
            providerId,
            model,
            request.prompt,
            request.dimensions.width.toString(),
            request.dimensions.height.toString(),
            request.format.name,
            request.purpose.name,
            request.seed?.toString() ?: "",
        )
    }
}
