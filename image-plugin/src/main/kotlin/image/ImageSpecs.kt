package image

/** Shared parsing of user-facing image purpose and format names. */
public object ImageSpecs {
    public fun parsePurpose(raw: String): ImagePurpose =
        ImagePurpose.entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) }
            ?: throw ImageGenerationException(
                "unknown image purpose '$raw' (expected one of ${ImagePurpose.entries.joinToString()})",
            )

    public fun parseFormat(raw: String): ImageFormat {
        val value = raw.trim()
        return ImageFormat.entries.firstOrNull {
            it.name.equals(value, ignoreCase = true) ||
                it.extension.equals(value.removePrefix("."), ignoreCase = true)
        } ?: throw ImageGenerationException(
            "unknown image format '$raw' (expected one of ${ImageFormat.entries.joinToString()})",
        )
    }
}
