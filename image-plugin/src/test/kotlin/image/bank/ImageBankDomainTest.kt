package image.bank

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ImageBankDomainTest {
    private fun candidate(
        id: String,
        license: ImageLicense,
        author: String = "Author",
        source: String = "https://example.org/page",
        download: String = "https://example.org/image.png",
        width: Int = 100,
        height: Int = 100,
    ): StockImageCandidate =
        StockImageCandidate(
            id = id,
            bank = "test",
            title = "Title",
            author = author,
            sourcePageUrl = source,
            downloadUrl = download,
            width = width,
            height = height,
            license = license,
            licenseUrl = "https://creativecommons.org/licenses/by/4.0/",
        )

    private class StubBank(
        override val id: String,
        private val results: List<StockImageCandidate>,
        private val failSearch: Boolean = false,
        private val bytes: ByteArray = byteArrayOf(1, 2, 3),
    ) : ImageBank {
        override fun search(query: ImageSourceQuery): List<StockImageCandidate> {
            if (failSearch) throw ImageBankException("$id failed")
            return results
        }

        override fun download(candidate: StockImageCandidate): ByteArray = bytes
    }

    @Test
    fun `license codes map to the expected policies`() {
        assertEquals(ImageLicense.CC0, ImageLicense.fromCode("cc0"))
        assertEquals(ImageLicense.PUBLIC_DOMAIN, ImageLicense.fromCode("pdm"))
        assertEquals(ImageLicense.CC_BY, ImageLicense.fromCode("by"))
        assertEquals(ImageLicense.CC_BY_SA, ImageLicense.fromCode("by-sa"))
        assertEquals(ImageLicense.CC_BY_NC, ImageLicense.fromCode("by-nc"))
        assertEquals(ImageLicense.OTHER, ImageLicense.fromCode("unknown"))
    }

    @Test
    fun `policy rejects non commercial and unknown licenses by default`() {
        val policy = LicensePolicy()
        assertTrue(policy.allows(ImageLicense.CC0))
        assertTrue(policy.allows(ImageLicense.CC_BY))
        assertTrue(policy.allows(ImageLicense.ROYALTY_FREE))
        assertFalse(policy.allows(ImageLicense.CC_BY_NC))
        assertFalse(policy.allows(ImageLicense.CC_BY_ND))
        assertFalse(policy.allows(ImageLicense.OTHER))
        assertTrue(LicensePolicy(allowNoDerivatives = true).allows(ImageLicense.CC_BY_ND))
    }

    @Test
    fun `policy can refuse attribution licenses`() {
        val policy = LicensePolicy(attributionAllowed = false)
        assertFalse(policy.allows(ImageLicense.CC_BY))
        assertTrue(policy.allows(ImageLicense.CC0))
    }

    @Test
    fun `query rejects blank text and non positive limit`() {
        assertFailsWith<IllegalArgumentException> { ImageSourceQuery(" ") }
        assertFailsWith<IllegalArgumentException> { ImageSourceQuery("forest", limit = 0) }
    }

    @Test
    fun `query rejects non positive page and negative minimum dimensions`() {
        assertFailsWith<IllegalArgumentException> { ImageSourceQuery("forest", page = 0) }
        assertFailsWith<IllegalArgumentException> { ImageSourceQuery("forest", minWidth = -1) }
        assertFailsWith<IllegalArgumentException> { ImageSourceQuery("forest", minHeight = -1) }
    }

    @Test
    fun `query defaults keep page one and no minimum resolution`() {
        val query = ImageSourceQuery("forest")
        assertEquals(1, query.page)
        assertEquals(0, query.minWidth)
        assertEquals(0, query.minHeight)
    }

    @Test
    fun `sourcer skips candidates below the minimum resolution`() {
        val small = candidate("small", ImageLicense.CC0, width = 640, height = 480)
        val large = candidate("large", ImageLicense.CC0, width = 1200, height = 630)
        val bank = StubBank("bank", listOf(small, large))

        val sourced =
            ImageSourcer(listOf(bank)).source(
                ImageSourceQuery("forest", minWidth = 800, minHeight = 600),
            )

        assertEquals("large", sourced.candidate.id)
    }

    @Test
    fun `sourcer fails when every candidate is below the minimum resolution`() {
        val small = candidate("small", ImageLicense.CC0, width = 640, height = 480)
        val bank = StubBank("bank", listOf(small))

        val error =
            assertFailsWith<ImageBankException> {
                ImageSourcer(listOf(bank)).source(
                    ImageSourceQuery("forest", minWidth = 800, minHeight = 600),
                )
            }

        assertTrue(error.message!!.contains("no image found"))
    }

    @Test
    fun `sourcer skips disallowed candidates and selects the first compatible`() {
        val nc = candidate("nc", ImageLicense.CC_BY_NC)
        val by = candidate("by", ImageLicense.CC_BY)
        val bank = StubBank("bank", listOf(nc, by))

        val sourced = ImageSourcer(listOf(bank)).source(ImageSourceQuery("forest"))

        assertEquals("by", sourced.candidate.id)
        assertEquals(ImageLicense.CC_BY, sourced.candidate.license)
        assertEquals("test", sourced.attribution().bank)
    }

    @Test
    fun `sourcer skips an attribution candidate with missing author`() {
        val missing = candidate("missing", ImageLicense.CC_BY, author = " ")
        val ok = candidate("ok", ImageLicense.CC0)
        val bank = StubBank("bank", listOf(missing, ok))

        val sourced = ImageSourcer(listOf(bank)).source(ImageSourceQuery("forest"))

        assertEquals("ok", sourced.candidate.id)
    }

    @Test
    fun `sourcer falls back to the next bank on failure`() {
        val failing = StubBank("first", emptyList(), failSearch = true)
        val second = StubBank("second", listOf(candidate("ok", ImageLicense.CC0)))

        val sourced = ImageSourcer(listOf(failing, second)).source(ImageSourceQuery("forest"))

        assertEquals("ok", sourced.candidate.id)
    }

    @Test
    fun `no bank configured fails explicitly`() {
        assertFailsWith<ImageBankException> {
            ImageSourcer(emptyList()).source(ImageSourceQuery("forest"))
        }
    }

    @Test
    fun `no compatible candidate fails with the bank failure`() {
        val bank = StubBank("bank", listOf(candidate("nc", ImageLicense.CC_BY_NC)))
        val error =
            assertFailsWith<ImageBankException> {
                ImageSourcer(listOf(bank)).source(ImageSourceQuery("forest"))
            }
        assertTrue(error.message!!.contains("bank"))
    }
}
