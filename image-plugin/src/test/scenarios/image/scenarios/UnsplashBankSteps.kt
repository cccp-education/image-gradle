package image.scenarios

import image.ImagePurpose
import image.bank.ImageBanksConfig
import image.bank.ImageSourceQuery
import image.bank.ImageSourcer
import image.bank.SourcedImage
import image.bank.UnsplashImageBank
import image.provider.FakeImageHttp
import image.provider.imageResponse
import image.provider.jsonResponse
import io.cucumber.java.en.Given
import io.cucumber.java.en.Then
import io.cucumber.java.en.When
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class UnsplashBankSteps {
    private var http = FakeImageHttp()
    private var sourced: SourcedImage? = null

    private fun enqueueSearch(text: String) {
        http.enqueue(
            jsonResponse(
                """
                {"results":[{"id":"u1","description":"$text","width":4000,"height":3000,
                  "urls":{"raw":"https://images.unsplash.com/photo-1?ixid=abc"},
                  "user":{"name":"Carol","links":{"html":"https://unsplash.com/@carol"}},
                  "links":{"html":"https://unsplash.com/photos/u1",
                    "download_location":"https://api.unsplash.com/photos/u1/download?ixid=abc"}}]}
                """.trimIndent(),
            ),
        )
    }

    private fun bank(): UnsplashImageBank = UnsplashImageBank("key", http, ImageBanksConfig(), sleeper = {})

    @Given("an unsplash search response for {string}")
    fun anUnsplashSearchResponse(text: String) {
        http = FakeImageHttp()
        sourced = null
        enqueueSearch(text)
    }

    @Given("an unsplash download tracking response")
    fun anUnsplashTrackingResponse() {
        http.enqueue(jsonResponse("""{"url":"https://images.unsplash.com/photo-1"}"""))
    }

    @Given("an unsplash image response")
    fun anUnsplashImageResponse() {
        http.enqueue(imageResponse(byteArrayOf(1, 2, 3), "image/png"))
    }

    @When("I search unsplash for {string} as {string}")
    fun searchUnsplash(
        text: String,
        purpose: String,
    ) {
        bank().search(ImageSourceQuery(text, ImagePurpose.valueOf(purpose), limit = 5))
    }

    @Then("the unsplash search request contains {string}")
    fun searchRequestContains(fragment: String) {
        val request = http.requests.single()
        assertTrue(request.url.contains(fragment), "expected ${request.url} to contain $fragment")
    }

    @When("I source from unsplash for {string}")
    fun sourceUnsplash(text: String) {
        sourced = ImageSourcer(listOf(bank())).source(ImageSourceQuery(text, ImagePurpose.OG_CARD))
    }

    @Then("the second unsplash request is the download tracking endpoint")
    fun secondRequestIsTracking() {
        assertEquals(3, http.requests.size)
        val tracking = http.requests[1]
        assertTrue(tracking.url.startsWith("https://api.unsplash.com/photos/u1/download"))
        assertEquals("Client-ID key", tracking.headers["Authorization"])
    }

    @Then("the third unsplash request uses the imgix url with {string} and {string}")
    fun thirdRequestUsesImgix(
        firstFragment: String,
        secondFragment: String,
    ) {
        val image = http.requests[2]
        assertTrue(image.url.startsWith("https://images.unsplash.com/photo-1"))
        assertTrue(image.url.contains(firstFragment))
        assertTrue(image.url.contains(secondFragment))
    }

    @Then("the unsplash attribution author is {string}")
    fun attributionAuthorIs(author: String) {
        val image = assertNotNull(sourced)
        assertEquals(author, image.candidate.author)
    }

    @Then("the unsplash attribution source page contains {string}")
    fun attributionSourcePageContains(fragment: String) {
        val image = assertNotNull(sourced)
        assertTrue(image.candidate.sourcePageUrl.contains(fragment))
    }
}
