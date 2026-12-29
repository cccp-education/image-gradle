package image

import java.io.ByteArrayInputStream
import javax.imageio.ImageIO

/** Enforces the requested dimensions and format on a provider image. */
public object ImageNormalizer {
    public fun normalize(
        sourceBytes: ByteArray,
        target: ImageDimensions,
        format: ImageFormat,
    ): ByteArray {
        val inspection = inspect(sourceBytes)
        if (inspection.format == format && inspection.dimensions == target) {
            return sourceBytes
        }
        return ImageRasterDeriver.derive(sourceBytes, target, format)
    }

    private data class Inspection(
        val format: ImageFormat,
        val dimensions: ImageDimensions,
    )

    private fun inspect(sourceBytes: ByteArray): Inspection {
        val input =
            ImageIO.createImageInputStream(ByteArrayInputStream(sourceBytes))
                ?: throw ImageGenerationException("cannot inspect source image")
        try {
            val readers = ImageIO.getImageReaders(input)
            if (!readers.hasNext()) throw ImageGenerationException("cannot decode source image")
            val reader = readers.next()
            try {
                val format = resolveFormat(reader.formatName)
                reader.input = input
                val dimensions = ImageDimensions(reader.getWidth(0), reader.getHeight(0))
                return Inspection(format, dimensions)
            } finally {
                reader.dispose()
            }
        } finally {
            input.close()
        }
    }

    private fun resolveFormat(formatName: String): ImageFormat =
        ImageFormat.entries.firstOrNull {
            it.name.equals(formatName, ignoreCase = true) ||
                it.extension.equals(formatName, ignoreCase = true)
        } ?: throw ImageGenerationException("unsupported source format: $formatName")
}
