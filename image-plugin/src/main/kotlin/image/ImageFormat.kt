package image

/**
 * Output image formats supported by the image engine.
 *
 * [extension] is the canonical file extension; [fromExtension] also accepts the
 * common aliases (`jpeg`).
 */
public enum class ImageFormat(
    public val mimeType: String,
    public val extension: String,
) {
    PNG("image/png", "png"),
    JPEG("image/jpeg", "jpg"),
    WEBP("image/webp", "webp"),
    ;

    public companion object {
        /** Resolves a format from a file extension (case-insensitive, leading dot ignored). */
        public fun fromExtension(extension: String): ImageFormat? =
            when (extension.removePrefix(".").lowercase()) {
                "png" -> PNG
                "jpg", "jpeg" -> JPEG
                "webp" -> WEBP
                else -> null
            }

        /** Resolves a format from an HTTP content type (parameters ignored). */
        public fun fromMimeType(mimeType: String): ImageFormat? =
            when (mimeType.substringBefore(";").trim().lowercase()) {
                "image/png" -> PNG
                "image/jpeg", "image/jpg" -> JPEG
                "image/webp" -> WEBP
                else -> null
            }
    }
}
