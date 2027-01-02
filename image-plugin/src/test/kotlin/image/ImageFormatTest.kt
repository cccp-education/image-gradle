package image

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ImageFormatTest {
    @Test
    fun `mime type and extension are declared`() {
        assertEquals("image/png", ImageFormat.PNG.mimeType)
        assertEquals("png", ImageFormat.PNG.extension)
        assertEquals("image/jpeg", ImageFormat.JPEG.mimeType)
        assertEquals("jpg", ImageFormat.JPEG.extension)
    }

    @Test
    fun `fromExtension is case-insensitive and accepts jpeg alias`() {
        assertEquals(ImageFormat.PNG, ImageFormat.fromExtension("PNG"))
        assertEquals(ImageFormat.PNG, ImageFormat.fromExtension(".png"))
        assertEquals(ImageFormat.JPEG, ImageFormat.fromExtension("JPG"))
        assertEquals(ImageFormat.JPEG, ImageFormat.fromExtension("jpeg"))
    }

    @Test
    fun `fromExtension returns null for an unknown extension`() {
        assertNull(ImageFormat.fromExtension("gif"))
    }

    @Test
    fun `fromMimeType resolves known types and ignores parameters`() {
        assertEquals(ImageFormat.PNG, ImageFormat.fromMimeType("image/png"))
        assertEquals(ImageFormat.JPEG, ImageFormat.fromMimeType("IMAGE/JPEG; charset=binary"))
        assertNull(ImageFormat.fromMimeType("image/webp"))
        assertNull(ImageFormat.fromMimeType("application/json"))
    }
}
