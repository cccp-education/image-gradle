package image

/**
 * The intended usage of a generated image; it fixes the default dimensions and
 * format so a caller only has to provide a prompt.
 */
public enum class ImagePurpose(
    public val defaultDimensions: ImageDimensions,
    public val defaultFormat: ImageFormat,
) {
    /** Illustration embedded in an article — square, PNG (bakery default). */
    ARTICLE(ImageDimensions.square(), ImageFormat.PNG),

    /** Open Graph / social card — 1200×630, PNG. */
    OG_CARD(ImageDimensions.ogCard(), ImageFormat.PNG),

    /** Platform thumbnail — 16:9 (1024×576), PNG. */
    THUMBNAIL(ImageDimensions.ogCardWide(), ImageFormat.PNG),
}
