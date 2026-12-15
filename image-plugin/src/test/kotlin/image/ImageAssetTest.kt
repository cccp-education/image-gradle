package image

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals

class ImageAssetTest {
    private fun asset(bytes: ByteArray) =
        ImageAsset(
            format = ImageFormat.PNG,
            dimensions = ImageDimensions.ogCard(),
            bytes = bytes,
            provider = "pollinations",
            prompt = "a red fox",
        )

    @Test
    fun `equality and hashing are content-based`() {
        val left = asset(byteArrayOf(1, 2, 3))
        val right = asset(byteArrayOf(1, 2, 3))
        assertEquals(left, right)
        assertEquals(left.hashCode(), right.hashCode())
    }

    @Test
    fun `different bytes are not equal`() {
        assertNotEquals(asset(byteArrayOf(1, 2, 3)), asset(byteArrayOf(1, 2, 4)))
    }

    @Test
    fun `size reflects the byte array`() {
        assertEquals(3, asset(byteArrayOf(1, 2, 3)).sizeBytes)
    }

    @Test
    fun `a blank provider is rejected`() {
        assertFailsWith<IllegalArgumentException> {
            ImageAsset(ImageFormat.PNG, ImageDimensions.ogCard(), byteArrayOf(1), " ", "prompt")
        }
    }
}
