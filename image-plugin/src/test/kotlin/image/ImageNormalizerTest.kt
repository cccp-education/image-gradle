package image

import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertSame

class ImageNormalizerTest {
    private fun imageBytes(
        width: Int,
        height: Int,
        format: String,
    ): ByteArray {
        val image = BufferedImage(width, height, BufferedImage.TYPE_INT_RGB)
        val output = ByteArrayOutputStream()
        ImageIO.write(image, format, output)
        return output.toByteArray()
    }

    @Test
    fun `a matching image is returned unchanged`() {
        val bytes = imageBytes(1200, 630, "png")

        val normalized = ImageNormalizer.normalize(bytes, ImageDimensions.ogCard(), ImageFormat.PNG)

        assertSame(bytes, normalized)
    }

    @Test
    fun `mismatched dimensions are cropped and scaled to the target`() {
        val bytes = imageBytes(100, 100, "png")

        val normalized = ImageNormalizer.normalize(bytes, ImageDimensions.ogCard(), ImageFormat.PNG)

        val image = ImageIO.read(ByteArrayInputStream(normalized))
        assertNotNull(image)
        assertEquals(1200, image.width)
        assertEquals(630, image.height)
    }

    @Test
    fun `a mismatched format is re-encoded to the target`() {
        val bytes = imageBytes(1200, 630, "jpg")

        val normalized = ImageNormalizer.normalize(bytes, ImageDimensions.ogCard(), ImageFormat.PNG)

        val image = ImageIO.read(ByteArrayInputStream(normalized))
        assertNotNull(image)
        assertEquals(1200, image.width)
        assertEquals(630, image.height)
        assertEquals(0x89.toByte(), normalized[0])
    }

    @Test
    fun `undecodable bytes fail`() {
        assertFailsWith<ImageGenerationException> {
            ImageNormalizer.normalize(byteArrayOf(1, 2, 3), ImageDimensions.ogCard(), ImageFormat.PNG)
        }
    }
}
