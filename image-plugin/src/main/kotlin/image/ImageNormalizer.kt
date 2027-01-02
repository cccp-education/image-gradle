package image

/** Enforces the requested dimensions and format on a provider image. */
public object ImageNormalizer {
    public fun normalize(
        sourceBytes: ByteArray,
        target: ImageDimensions,
        format: ImageFormat,
    ): ByteArray {
        val inspection = ImageInspector.inspect(sourceBytes)
        if (inspection.format == format && inspection.dimensions == target) {
            return sourceBytes
        }
        return ImageRasterDeriver.derive(sourceBytes, target, format)
    }
}
