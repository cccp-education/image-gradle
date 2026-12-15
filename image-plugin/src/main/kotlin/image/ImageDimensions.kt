package image

/** Pixel dimensions of an image (strictly positive). */
data class ImageDimensions(
    val width: Int,
    val height: Int,
) {
    init {
        require(width > 0) { "width must be positive: $width" }
        require(height > 0) { "height must be positive: $height" }
    }

    /** `width / height`. */
    val aspectRatio: Double get() = width.toDouble() / height.toDouble()

    /**
     * Center-crops this source to [target]'s aspect ratio (the same geometry as
     * the bakery engine). It never scales: it returns the source region that
     * covers the target ratio, centred, for a renderer to resize afterwards.
     */
    fun centerCropTo(target: ImageDimensions): ImageCrop {
        val targetRatio = target.aspectRatio
        val cropWidth = if (aspectRatio > targetRatio) (height * targetRatio).toInt() else width
        val cropHeight = if (aspectRatio > targetRatio) height else (width / targetRatio).toInt()
        return ImageCrop(
            x = (width - cropWidth) / 2,
            y = (height - cropHeight) / 2,
            width = cropWidth,
            height = cropHeight,
        )
    }

    companion object {
        /** Open Graph card — the 1200×630 standard. */
        fun ogCard(): ImageDimensions = ImageDimensions(1200, 630)

        /** Wide 16:9 card (1024×576), the alternative to [ogCard]. */
        fun ogCardWide(): ImageDimensions = ImageDimensions(1024, 576)

        /** Square illustration — the bakery engine default (1024×1024). */
        fun square(): ImageDimensions = ImageDimensions(1024, 1024)
    }
}
