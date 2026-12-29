package image

/**
 * Output image formats supported by the image engine.
 *
 * [extension] is the canonical file extension; [fromExtension] also accepts the
 * common aliases (`jpeg`).
 */
enum class ImageFormat(
    val mimeType: String,
    val extension: String,
) {
    PNG("image/png", "png"),
    JPEG("image/jpeg", "jpg"),
    WEBP("image/webp", "webp"),
    ;

    companion object {
        /** Resolves a format from a file extension (case-insensitive, leading dot ignored). */
        fun fromExtension(extension: String): ImageFormat? =
            when (extension.removePrefix(".").lowercase()) {
                "png" -> PNG
                "jpg", "jpeg" -> JPEG
                "webp" -> WEBP
                else -> null
            }

        /** Resolves a format from an HTTP content type (parameters ignored). */
        fun fromMimeType(mimeType: String): ImageFormat? =
            when (mimeType.substringBefore(";").trim().lowercase()) {
                "image/png" -> PNG
                "image/jpeg", "image/jpg" -> JPEG
                "image/webp" -> WEBP
                else -> null
            }
    }
}
