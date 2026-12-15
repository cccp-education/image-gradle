package image

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class ImageDimensionsTest {
    @Test
    fun `dimensions must be strictly positive`() {
        assertFailsWith<IllegalArgumentException> { ImageDimensions(0, 10) }
        assertFailsWith<IllegalArgumentException> { ImageDimensions(10, 0) }
    }

    @Test
    fun `aspect ratio is width over height`() {
        assertEquals(2.0, ImageDimensions(200, 100).aspectRatio)
    }

    @Test
    fun `named dimensions follow the Open Graph and bakery conventions`() {
        assertEquals(ImageDimensions(1200, 630), ImageDimensions.ogCard())
        assertEquals(ImageDimensions(1024, 576), ImageDimensions.ogCardWide())
        assertEquals(ImageDimensions(1024, 1024), ImageDimensions.square())
    }

    @Test
    fun `center-crop of a square source to 16 by 9 keeps full width and centres vertically`() {
        val crop = ImageDimensions.square().centerCropTo(ImageDimensions.ogCardWide())
        assertEquals(ImageCrop(x = 0, y = 224, width = 1024, height = 576), crop)
    }

    @Test
    fun `center-crop of a too-wide source keeps full height`() {
        val crop = ImageDimensions(2000, 1000).centerCropTo(ImageDimensions.ogCardWide())
        assertEquals(ImageCrop(x = 111, y = 0, width = 1777, height = 1000), crop)
    }

    @Test
    fun `center-crop of a tall source keeps full width`() {
        val crop = ImageDimensions(800, 1200).centerCropTo(ImageDimensions.square())
        assertEquals(ImageCrop(x = 0, y = 200, width = 800, height = 800), crop)
    }
}
