package image

/** A rectangular region of a source image, in pixels. */
public data class ImageCrop(
    public val x: Int,
    public val y: Int,
    public val width: Int,
    public val height: Int,
)
