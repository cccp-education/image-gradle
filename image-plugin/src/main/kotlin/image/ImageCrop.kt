package image

/** A rectangular region of a source image, in pixels. */
data class ImageCrop(
    val x: Int,
    val y: Int,
    val width: Int,
    val height: Int,
)
