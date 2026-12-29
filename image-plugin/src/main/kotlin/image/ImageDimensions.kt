package image

/** Pixel dimensions of an image (strictly positive). */
public data class ImageDimensions(
    public val width: Int,
    public val height: Int,
) {
    init {
        require(width > 0) { "width must be positive: $width" }
        require(height > 0) { "height must be positive: $height" }
    }

    /** `width / height`. */
    public val aspectRatio: Double get() = width.toDouble() / height.toDouble()

    /**
     * Center-crops this source to [target]'s aspect ratio (the same geometry as
     * the bakery engine). It never scales: it returns the source region that
     * covers the target ratio, centred, for a renderer to resize afterwards.
     */
    public fun centerCropTo(target: ImageDimensions): ImageCrop {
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

    public companion object {
        private const val OG_CARD_WIDTH = 1200
        private const val OG_CARD_HEIGHT = 630
        private const val WIDE_WIDTH = 1024
        private const val WIDE_HEIGHT = 576
        private const val SQUARE_SIZE = 1024

        /** Open Graph card — the 1200×630 standard. */
        public fun ogCard(): ImageDimensions = ImageDimensions(OG_CARD_WIDTH, OG_CARD_HEIGHT)

        /** Wide 16:9 card (1024×576), the alternative to [ogCard]. */
        public fun ogCardWide(): ImageDimensions = ImageDimensions(WIDE_WIDTH, WIDE_HEIGHT)

        /** Square illustration — the bakery engine default (1024×1024). */
        public fun square(): ImageDimensions = ImageDimensions(SQUARE_SIZE, SQUARE_SIZE)
    }
}
