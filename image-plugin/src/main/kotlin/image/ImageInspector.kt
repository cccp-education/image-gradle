package image

import java.io.ByteArrayInputStream
import javax.imageio.ImageIO

/** Format and dimensions measured from image bytes. */
public data class ImageInspection(
    public val format: ImageFormat,
    public val dimensions: ImageDimensions,
)

/** Probes the real format and dimensions of encoded image bytes. */
public object ImageInspector {
    /** Inspects [sourceBytes], throwing when the bytes cannot be decoded. */
    public fun inspect(sourceBytes: ByteArray): ImageInspection = inspectOrNull(sourceBytes) ?: cannotDecode()

    /** Inspects [sourceBytes], returning `null` when they are not a supported image. */
    public fun inspectOrNull(sourceBytes: ByteArray): ImageInspection? {
        val input = ImageIO.createImageInputStream(ByteArrayInputStream(sourceBytes))
        val inspection =
            if (input == null) {
                null
            } else {
                try {
                    runCatching {
                        val readers = ImageIO.getImageReaders(input)
                        if (!readers.hasNext()) {
                            null
                        } else {
                            val reader = readers.next()
                            try {
                                resolveFormat(reader.formatName)?.let { format ->
                                    reader.input = input
                                    ImageInspection(format, ImageDimensions(reader.getWidth(0), reader.getHeight(0)))
                                }
                            } finally {
                                reader.dispose()
                            }
                        }
                    }.getOrNull()
                } finally {
                    input.close()
                }
            }
        return inspection
    }

    private fun cannotDecode(): Nothing = throw ImageGenerationException("cannot decode source image")

    private fun resolveFormat(formatName: String): ImageFormat? =
        ImageFormat.entries.firstOrNull {
            it.name.equals(formatName, ignoreCase = true) ||
                it.extension.equals(formatName, ignoreCase = true)
        }
}
