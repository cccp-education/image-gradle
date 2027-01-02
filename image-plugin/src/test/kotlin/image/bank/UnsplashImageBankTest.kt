package image.bank

import image.ImagePurpose
import image.provider.FakeImageHttp
import image.provider.imageResponse
import image.provider.jsonResponse
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class UnsplashImageBankTest {
    private fun searchJson(
        id: String = "u1",
        rawUrl: String = "https://images.unsplash.com/photo-1?ixid=abc",
        fullUrl: String = "https://images.unsplash.com/photo-1",
        pageUrl: String = "https://unsplash.com/photos/u1",
        downloadLocation: String = "https://api.unsplash.com/photos/u1/download?ixid=abc",
    ): String =
        """
        {"results":[{
          "id":"$id",
          "description":"Trees",
          "alt_description":"green trees",
          "width":4000,
          "height":3000,
          "urls":{"raw":"$rawUrl","full":"$fullUrl"},
          "user":{"name":"Carol","links":{"html":"https://unsplash.com/@carol"}},
          "links":{"html":"$pageUrl","download_location":"$downloadLocation"}
        }]}
        """.trimIndent()

    private fun candidate(
        downloadUrl: String = "https://images.unsplash.com/photo-1?w=1200&h=630&fit=crop",
        downloadLocation: String? = "https://api.unsplash.com/photos/u1/download?ixid=abc",
    ): StockImageCandidate =
        StockImageCandidate(
            id = "u1",
            bank = "unsplash",
            title = "Trees",
            author = "Carol",
            sourcePageUrl = "https://unsplash.com/photos/u1?utm_source=cccp-education&utm_medium=referral",
            downloadUrl = downloadUrl,
            width = 4000,
            height = 3000,
            license = ImageLicense.ROYALTY_FREE,
            licenseUrl = "https://unsplash.com/license",
            authorProfileUrl = "https://unsplash.com/@carol",
            downloadLocationUrl = downloadLocation,
        )

    @Test
    fun `search maps purpose orientation and conforming filters`() {
        val http = FakeImageHttp()
        http.enqueue(jsonResponse(searchJson()))
        val bank =
            UnsplashImageBank(
                "key",
                http,
                ImageBanksConfig(unsplashUtmSource = "cccp-education", unsplashLang = "en"),
                sleeper = {},
            )

        bank.search(ImageSourceQuery("forest", ImagePurpose.OG_CARD, language = "fr", limit = 5))

        val url = http.requests.single().url
        assertTrue(url.startsWith("https://api.unsplash.com/search/photos?"))
        assertTrue(url.contains("query=forest"))
        assertTrue(url.contains("per_page=5"))
        assertTrue(url.contains("page=1"))
        assertTrue(url.contains("orientation=landscape"))
        assertTrue(url.contains("content_filter=high"))
        assertTrue(url.contains("order_by=relevant"))
        assertTrue(url.contains("lang=fr"))
        assertEquals("Client-ID key", http.requests.single().headers["Authorization"])
        assertEquals("v1", http.requests.single().headers["Accept-Version"])
    }

    @Test
    fun `search forwards the requested page`() {
        val http = FakeImageHttp()
        http.enqueue(jsonResponse(searchJson()))
        val bank = UnsplashImageBank("key", http, sleeper = {})

        bank.search(ImageSourceQuery("forest", limit = 5, page = 3))

        val url = http.requests.single().url
        assertTrue(url.contains("page=3"))
    }

    @Test
    fun `orientation is landscape for cards and thumbnails and squarish for articles`() {
        assertEquals("landscape", UnsplashImageBank.orientationFor(ImagePurpose.OG_CARD))
        assertEquals("landscape", UnsplashImageBank.orientationFor(ImagePurpose.THUMBNAIL))
        assertEquals("squarish", UnsplashImageBank.orientationFor(ImagePurpose.ARTICLE))
    }

    @Test
    fun `search honors custom config filters and default language`() {
        val http = FakeImageHttp()
        http.enqueue(jsonResponse(searchJson()))
        val bank =
            UnsplashImageBank(
                "key",
                http,
                ImageBanksConfig(
                    unsplashOrderBy = "latest",
                    unsplashContentFilter = "low",
                    unsplashLang = "de",
                    unsplashUtmSource = "my app",
                ),
                sleeper = {},
            )

        val candidate = bank.search(ImageSourceQuery("forest", ImagePurpose.ARTICLE, limit = 3)).single()

        val url = http.requests.single().url
        assertTrue(url.contains("orientation=squarish"))
        assertTrue(url.contains("content_filter=low"))
        assertTrue(url.contains("order_by=latest"))
        assertTrue(url.contains("lang=de"))
        assertTrue(candidate.sourcePageUrl.contains("utm_source=my%20app"))
        assertTrue(candidate.downloadUrl.contains("w=1024&h=1024&fit=crop"))
    }

    @Test
    fun `search parses conforming metadata with imgix url and utm page`() {
        val http = FakeImageHttp()
        http.enqueue(jsonResponse(searchJson()))

        val candidate = UnsplashImageBank("key", http, sleeper = {}).search(ImageSourceQuery("forest")).single()

        assertEquals("unsplash", candidate.bank)
        assertEquals("u1", candidate.id)
        assertEquals("Trees", candidate.title)
        assertEquals("Carol", candidate.author)
        assertEquals("https://unsplash.com/@carol", candidate.authorProfileUrl)
        assertEquals(
            "https://unsplash.com/photos/u1?utm_source=cccp-education&utm_medium=referral",
            candidate.sourcePageUrl,
        )
        assertEquals(
            "https://images.unsplash.com/photo-1?ixid=abc&w=1200&h=630&fit=crop",
            candidate.downloadUrl,
        )
        assertEquals("https://api.unsplash.com/photos/u1/download?ixid=abc", candidate.downloadLocationUrl)
        assertEquals(ImageLicense.ROYALTY_FREE, candidate.license)
        assertEquals("https://unsplash.com/license", candidate.licenseUrl)
    }

    @Test
    fun `search falls back to full url default page link and download endpoint`() {
        val http = FakeImageHttp()
        http.enqueue(
            jsonResponse(
                """
                {"results":[{"id":"u2","alt_description":"Lake","width":10,"height":10,
                  "urls":{"raw":"","full":"https://images.unsplash.com/photo-2"},
                  "user":{"name":"Dan"},
                  "links":{"html":"","download_location":""}}]}
                """.trimIndent(),
            ),
        )

        val candidate = UnsplashImageBank("key", http, sleeper = {}).search(ImageSourceQuery("lake")).single()

        assertEquals("https://images.unsplash.com/photo-2?w=1200&h=630&fit=crop", candidate.downloadUrl)
        assertEquals(
            "https://unsplash.com/photos/u2?utm_source=cccp-education&utm_medium=referral",
            candidate.sourcePageUrl,
        )
        assertEquals("https://api.unsplash.com/photos/u2/download", candidate.downloadLocationUrl)
        assertNull(candidate.authorProfileUrl)
    }

    @Test
    fun `download tracks the download before fetching the imgix image`() {
        val http = FakeImageHttp()
        http.enqueue(jsonResponse("""{"url":"https://images.unsplash.com/photo-1"}"""))
        http.enqueue(imageResponse(byteArrayOf(9, 8, 7), "image/jpeg"))
        val bank = UnsplashImageBank("key", http, sleeper = {})
        val candidate = candidate()

        val bytes = bank.download(candidate)

        assertContentEquals(byteArrayOf(9, 8, 7), bytes)
        assertEquals(2, http.requests.size)
        val tracking = http.requests[0]
        assertEquals(candidate.downloadLocationUrl, tracking.url)
        assertEquals("Client-ID key", tracking.headers["Authorization"])
        val image = http.requests[1]
        assertEquals(candidate.downloadUrl, image.url)
        assertNull(image.headers["Authorization"])
    }

    @Test
    fun `download falls back to the official download endpoint when no location is set`() {
        val http = FakeImageHttp()
        http.enqueue(jsonResponse("""{"url":"https://images.unsplash.com/photo-1"}"""))
        http.enqueue(imageResponse())
        val bank = UnsplashImageBank("key", http, sleeper = {})

        bank.download(candidate(downloadLocation = null))

        assertEquals("https://api.unsplash.com/photos/u1/download", http.requests[0].url)
        assertEquals(2, http.requests.size)
    }

    @Test
    fun `download stops when the tracking call is unauthorized`() {
        val http = FakeImageHttp()
        http.enqueue(imageResponse(byteArrayOf(), "application/json", status = 401))
        val bank = UnsplashImageBank("key", http, sleeper = {})

        val error = assertFailsWith<ImageBankException> { bank.download(candidate()) }

        assertEquals(1, http.requests.size)
        assertTrue(error.message!!.contains("unauthorized"))
        assertFalse(error.message!!.contains("Client-ID"))
    }

    @Test
    fun `download retries a rate limited tracking call with bounded attempts`() {
        val http = FakeImageHttp()
        http.enqueue(
            imageResponse(
                bytes = byteArrayOf(),
                contentType = "application/json",
                status = 429,
                headers = mapOf("Retry-After" to "1"),
            ),
        )
        http.enqueue(jsonResponse("""{"url":"https://images.unsplash.com/photo-1"}"""))
        http.enqueue(imageResponse(byteArrayOf(4, 5, 6), "image/png"))
        val sleeps = mutableListOf<Long>()
        val bank = UnsplashImageBank("key", http, ImageBanksConfig(), sleeper = { sleeps += it })

        val bytes = bank.download(candidate())

        assertContentEquals(byteArrayOf(4, 5, 6), bytes)
        assertEquals(3, http.requests.size)
        assertEquals(listOf(1000L), sleeps)
    }

    @Test
    fun `sourcer with the unsplash bank enriches the attribution`() {
        val http = FakeImageHttp()
        http.enqueue(jsonResponse(searchJson()))
        http.enqueue(jsonResponse("""{"url":"https://images.unsplash.com/photo-1"}"""))
        http.enqueue(imageResponse(byteArrayOf(1, 2, 3), "image/png"))
        val bank = UnsplashImageBank("key", http, sleeper = {})

        val sourced =
            ImageSourcer(listOf(bank), LicensePolicy.unsplash())
                .source(ImageSourceQuery("forest", ImagePurpose.OG_CARD))
        val attribution = sourced.attribution()

        assertEquals(3, http.requests.size)
        assertEquals("Carol", attribution.author)
        assertEquals("https://unsplash.com/@carol", attribution.authorProfileUrl)
        assertEquals(
            "https://unsplash.com/photos/u1?utm_source=cccp-education&utm_medium=referral",
            attribution.sourcePageUrl,
        )
        assertEquals("https://api.unsplash.com/photos/u1/download?ixid=abc", attribution.downloadLocationUrl)
    }

    @Test
    fun `dedicated unsplash policy requires an author and a source page`() {
        val policy = LicensePolicy.unsplash()
        val noAuthor = candidate(downloadLocation = null).copy(author = " ")
        val valid = candidate(downloadLocation = null)
        val bank =
            object : ImageBank {
                override val id: String = "unsplash"

                override fun search(query: ImageSourceQuery): List<StockImageCandidate> = listOf(noAuthor, valid)

                override fun download(candidate: StockImageCandidate): ByteArray = byteArrayOf(1)
            }

        val sourced = ImageSourcer(listOf(bank), policy).source(ImageSourceQuery("forest"))

        assertEquals("Carol", sourced.candidate.author)
        assertTrue(policy.requiresAttribution(ImageLicense.ROYALTY_FREE))
        assertFalse(LicensePolicy().requiresAttribution(ImageLicense.ROYALTY_FREE))
        assertTrue(LicensePolicy().allows(ImageLicense.ROYALTY_FREE))
    }
}
