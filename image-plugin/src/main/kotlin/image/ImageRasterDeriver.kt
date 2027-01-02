package image

import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import javax.imageio.ImageIO

/** Non-destructive raster derivative: center-crop to the target ratio, then scale. */
public object ImageRasterDeriver {
    public fun derive(
        sourceBytes: ByteArray,
        target: ImageDimensions,
        format: ImageFormat,
    ): ByteArray {
        val source =
            ImageIO.read(ByteArrayInputStream(sourceBytes))
                ?: throw ImageGenerationException("cannot decode source image")
        val crop = ImageDimensions(source.width, source.height).centerCropTo(target)
        val cropped = source.getSubimage(crop.x, crop.y, crop.width, crop.height)
        val targetType =
            if (format != ImageFormat.JPEG && source.colorModel.hasAlpha()) {
                BufferedImage.TYPE_INT_ARGB
            } else {
                BufferedImage.TYPE_INT_RGB
            }
        val scaled = BufferedImage(target.width, target.height, targetType)
        val graphics = scaled.createGraphics()
        try {
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR)
            graphics.drawImage(cropped, 0, 0, target.width, target.height, null)
        } finally {
            graphics.dispose()
        }
        val output = ByteArrayOutputStream()
        if (!ImageIO.write(scaled, format.extension, output)) {
            throw ImageGenerationException("unsupported image format: ${format.name}")
        }
        return output.toByteArray()
    }
}
