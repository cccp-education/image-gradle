package image

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class ImageRequestTest {
    @Test
    fun `forPurpose applies the purpose defaults`() {
        val request = ImageRequest.forPurpose("a red fox", ImagePurpose.OG_CARD)
        assertEquals(ImageDimensions.ogCard(), request.dimensions)
        assertEquals(ImageFormat.PNG, request.format)
        assertEquals(ImagePurpose.OG_CARD, request.purpose)
        assertNull(request.seed)
    }

    @Test
    fun `thumbnail defaults are 16 by 9`() {
        val request = ImageRequest.forPurpose("cover", ImagePurpose.THUMBNAIL)
        assertEquals(ImageDimensions(1024, 576), request.dimensions)
    }

    @Test
    fun `seed is carried through`() {
        assertEquals(42L, ImageRequest.forPurpose("x", ImagePurpose.ARTICLE, seed = 42L).seed)
    }

    @Test
    fun `a blank prompt is rejected`() {
        assertFailsWith<IllegalArgumentException> {
            ImageRequest("   ", ImageDimensions.ogCard(), ImageFormat.PNG, ImagePurpose.OG_CARD)
        }
    }
}
