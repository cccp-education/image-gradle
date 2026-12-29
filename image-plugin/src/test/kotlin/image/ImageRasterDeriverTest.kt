package image

import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class ImageRasterDeriverTest {
    private fun pngBytes(
        width: Int,
        height: Int,
    ): ByteArray {
        val image = BufferedImage(width, height, BufferedImage.TYPE_INT_RGB)
        val output = ByteArrayOutputStream()
        ImageIO.write(image, "png", output)
        return output.toByteArray()
    }

    private fun dimensionsOf(bytes: ByteArray): Pair<Int, Int> {
        val image = ImageIO.read(ByteArrayInputStream(bytes))
        assertNotNull(image)
        return image.width to image.height
    }

    @Test
    fun `derives an OG card with the target dimensions`() {
        val derived = ImageRasterDeriver.derive(pngBytes(300, 200), ImageDimensions.ogCard(), ImageFormat.PNG)
        assertEquals(1200 to 630, dimensionsOf(derived))
    }

    @Test
    fun `derives a thumbnail with the target dimensions`() {
        val derived = ImageRasterDeriver.derive(pngBytes(100, 100), ImageDimensions.ogCardWide(), ImageFormat.PNG)
        assertEquals(1024 to 576, dimensionsOf(derived))
    }

    @Test
    fun `writes a JPEG derivative`() {
        val derived = ImageRasterDeriver.derive(pngBytes(300, 200), ImageDimensions.ogCard(), ImageFormat.JPEG)
        assertTrue(derived.size > 0)
        assertEquals(1200 to 630, dimensionsOf(derived))
    }

    @Test
    fun `rejects undecodable bytes`() {
        assertFailsWith<ImageGenerationException> {
            ImageRasterDeriver.derive(byteArrayOf(1, 2, 3), ImageDimensions.ogCard(), ImageFormat.PNG)
        }
    }

    @Test
    fun `rejects an unsupported output format`() {
        assertFailsWith<ImageGenerationException> {
            ImageRasterDeriver.derive(pngBytes(100, 100), ImageDimensions.ogCard(), ImageFormat.WEBP)
        }
    }
}
