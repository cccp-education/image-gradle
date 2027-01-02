package image.bank

import image.ImagePurpose
import image.provider.FakeImageHttp
import image.provider.imageResponse
import image.provider.jsonResponse
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ImageBankAdaptersTest {
    private val query = ImageSourceQuery("forest", ImagePurpose.OG_CARD, limit = 2)

    @Test
    fun `openverse searches and parses candidates`() {
        val http = FakeImageHttp()
        http.enqueue(
            jsonResponse(
                """
                {"results":[
                  {"id":"1","title":"Forest","creator":"Alice","url":"https://img/1.png",
                   "foreign_landing_url":"https://page/1","width":1200,"height":630,
                   "license":"by","license_url":"https://cc/by"}
                ]}
                """.trimIndent(),
            ),
        )
        val bank = OpenverseImageBank(http, "https://api.openverse.org")

        val candidates = bank.search(query)

        assertEquals(1, candidates.size)
        val candidate = candidates.single()
        assertEquals("openverse", candidate.bank)
        assertEquals("Alice", candidate.author)
        assertEquals(1200, candidate.width)
        assertEquals(ImageLicense.CC_BY, candidate.license)
        val url = http.requests.single().url
        assertTrue(url.startsWith("https://api.openverse.org/v1/images/?q=forest"))
        assertTrue(url.contains("page_size=2"))
        assertTrue(url.contains("page=1"))
    }

    @Test
    fun `openverse forwards page and language`() {
        val http = FakeImageHttp()
        http.enqueue(jsonResponse("""{"results":[]}"""))

        OpenverseImageBank(http).search(ImageSourceQuery("forest", limit = 2, page = 3, language = "fr"))

        val url = http.requests.single().url
        assertTrue(url.contains("page=3"))
        assertTrue(url.contains("language=fr"))
        assertTrue(url.contains("page_size=2"))
    }

    @Test
    fun `wikimedia paginates with the generator offset`() {
        val http = FakeImageHttp()
        http.enqueue(jsonResponse("""{"query":{"pages":{}}}"""))

        WikimediaCommonsImageBank(http).search(ImageSourceQuery("forest", limit = 5, page = 3))

        val url = http.requests.single().url
        assertTrue(url.contains("gsrlimit=5"))
        assertTrue(url.contains("gsroffset=10"))
    }

    @Test
    fun `wikimedia parses pages and strips html from the author`() {
        val http = FakeImageHttp()
        http.enqueue(
            jsonResponse(
                """
                {"query":{"pages":{"42":{"title":"File:Forest.jpg","imageinfo":[{
                  "url":"https://upload/forest.jpg","width":800,"height":600,
                  "descriptionurl":"https://commons/File:Forest.jpg",
                  "extmetadata":{
                    "LicenseShortName":{"value":"CC BY-SA 4.0"},
                    "Artist":{"value":"<a href='x'>Bob</a>"},
                    "LicenseUrl":{"value":"https://cc/by-sa"}
                  }}]}}}}
                """.trimIndent(),
            ),
        )
        val bank = WikimediaCommonsImageBank(http)

        val candidate = bank.search(query).single()

        assertEquals("wikimedia", candidate.bank)
        assertEquals("Forest.jpg", candidate.title)
        assertEquals("Bob", candidate.author)
        assertEquals(ImageLicense.CC_BY_SA, candidate.license)
        val url = http.requests.single().url
        assertTrue(url.contains("generator=search"))
    }

    @Test
    fun `unsplash pexels and pixabay resolve only with keys`() {
        val env =
            mapOf(
                "UNSPLASH_ACCESS_KEY" to "u",
                "PEXELS_API_KEY" to "p",
                "PIXABAY_API_KEY" to "x",
            )
        val resolved = ImageBankResolver(ImageBanksConfig(), { env[it] }, FakeImageHttp()).resolve()

        assertEquals(listOf("openverse", "wikimedia", "unsplash", "pexels", "pixabay"), resolved.map { it.id })
        val withoutKeys = ImageBankResolver(ImageBanksConfig(), { null }, FakeImageHttp()).resolve()
        assertEquals(listOf("openverse", "wikimedia"), withoutKeys.map { it.id })
    }

    @Test
    fun `bank environment variable names are configurable`() {
        val env =
            mapOf(
                "MY_UNSPLASH" to "u",
                "MY_PEXELS" to "p",
                "MY_PIXABAY" to "x",
            )
        val config =
            ImageBanksConfig(
                bankOrder = listOf("unsplash", "pexels", "pixabay"),
                unsplashAccessKeyEnv = "MY_UNSPLASH",
                pexelsApiKeyEnv = "MY_PEXELS",
                pixabayApiKeyEnv = "MY_PIXABAY",
            )

        val resolved = ImageBankResolver(config, { env[it] }, FakeImageHttp()).resolve()

        assertEquals(listOf("unsplash", "pexels", "pixabay"), resolved.map { it.id })
    }

    @Test
    fun `unsplash searches with client id header`() {
        val http = FakeImageHttp()
        http.enqueue(
            jsonResponse(
                """
                {"results":[{"id":"u1","description":"Trees","width":1000,"height":800,
                  "urls":{"raw":"https://img/u1.png"},"user":{"name":"Carol"},
                  "links":{"html":"https://unsplash/u1"}}]}
                """.trimIndent(),
            ),
        )
        val candidate = UnsplashImageBank("key", http).search(query).single()

        assertEquals("unsplash", candidate.bank)
        assertEquals(ImageLicense.ROYALTY_FREE, candidate.license)
        assertEquals("Carol", candidate.author)
        assertEquals("Client-ID key", http.requests.single().headers["Authorization"])
    }

    @Test
    fun `pexels searches with authorization header`() {
        val http = FakeImageHttp()
        http.enqueue(
            jsonResponse(
                """
                {"photos":[{"id":7,"alt":"Lake","photographer":"Dan","url":"https://pexels/7",
                  "width":900,"height":600,"src":{"original":"https://img/7.png"}}]}
                """.trimIndent(),
            ),
        )
        val candidate = PexelsImageBank("key", http).search(query).single()

        assertEquals("pexels", candidate.bank)
        assertEquals("Dan", candidate.author)
        assertEquals("key", http.requests.single().headers["Authorization"])
        val url = http.requests.single().url
        assertTrue(url.contains("page=1"))
    }

    @Test
    fun `pexels forwards the requested page`() {
        val http = FakeImageHttp()
        http.enqueue(jsonResponse("""{"photos":[]}"""))

        PexelsImageBank("key", http).search(ImageSourceQuery("forest", limit = 2, page = 4))

        val url = http.requests.single().url
        assertTrue(url.contains("page=4"))
    }

    @Test
    fun `pixabay searches with the key in the query`() {
        val http = FakeImageHttp()
        http.enqueue(
            jsonResponse(
                """
                {"hits":[{"id":9,"tags":"mountain","user":"Eve","pageURL":"https://pixabay/9",
                  "largeImageURL":"https://img/9.png","imageWidth":640,"imageHeight":480}]}
                """.trimIndent(),
            ),
        )
        val candidate = PixabayImageBank("secret", http).search(query).single()

        assertEquals("pixabay", candidate.bank)
        assertEquals("Eve", candidate.author)
        val url = http.requests.single().url
        assertTrue(url.contains("key=secret"))
        assertTrue(url.contains("page=1"))
    }

    @Test
    fun `pixabay forwards page and language`() {
        val http = FakeImageHttp()
        http.enqueue(jsonResponse("""{"hits":[]}"""))

        PixabayImageBank("secret", http).search(ImageSourceQuery("forest", limit = 2, page = 2, language = "fr"))

        val url = http.requests.single().url
        assertTrue(url.contains("page=2"))
        assertTrue(url.contains("lang=fr"))
    }

    @Test
    fun `download returns the image bytes`() {
        val http = FakeImageHttp()
        http.enqueue(imageResponse(byteArrayOf(4, 5, 6), "image/png"))
        val candidate =
            StockImageCandidate(
                id = "1",
                bank = "openverse",
                title = "Forest",
                author = "Alice",
                sourcePageUrl = "https://page/1",
                downloadUrl = "https://img/1.png",
                width = 10,
                height = 10,
                license = ImageLicense.CC_BY,
            )
        val bytes = OpenverseImageBank(http).download(candidate)
        assertContentEquals(byteArrayOf(4, 5, 6), bytes)
    }
}
