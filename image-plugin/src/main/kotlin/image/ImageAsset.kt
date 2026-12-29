package image

/**
 * A generated image, provider-agnostic.
 *
 * [bytes] is raw image content; equality and hashing are content-based so two
 * assets generated identically compare equal.
 */
class ImageAsset(
    val format: ImageFormat,
    val dimensions: ImageDimensions,
    val bytes: ByteArray,
    val provider: String,
    val prompt: String,
) {
    init {
        require(provider.isNotBlank()) { "provider must not be blank" }
        require(prompt.isNotBlank()) { "prompt must not be blank" }
    }

    val sizeBytes: Int get() = bytes.size

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is ImageAsset) return false
        return format == other.format &&
            dimensions == other.dimensions &&
            provider == other.provider &&
            prompt == other.prompt &&
            bytes.contentEquals(other.bytes)
    }

    override fun hashCode(): Int {
        var result = format.hashCode()
        result = 31 * result + dimensions.hashCode()
        result = 31 * result + bytes.contentHashCode()
        result = 31 * result + provider.hashCode()
        result = 31 * result + prompt.hashCode()
        return result
    }

    override fun toString(): String =
        "ImageAsset(format=$format, dimensions=$dimensions, " +
            "sizeBytes=$sizeBytes, provider=$provider)"
}
