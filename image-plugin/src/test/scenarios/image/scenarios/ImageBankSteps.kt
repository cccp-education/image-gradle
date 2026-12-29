package image.scenarios

import image.ImagePurpose
import image.bank.ImageBank
import image.bank.ImageLicense
import image.bank.ImageSourceQuery
import image.bank.ImageSourcer
import image.bank.OpenverseImageBank
import image.bank.StockImageCandidate
import image.provider.FakeImageHttp
import image.provider.imageResponse
import image.provider.jsonResponse
import io.cucumber.java.en.Given
import io.cucumber.java.en.Then
import io.cucumber.java.en.When
import kotlin.test.assertEquals

class ImageBankSteps {
    private val candidates = mutableListOf<StockImageCandidate>()
    private var sourcedLicense: ImageLicense? = null
    private var sourcedBank: String? = null
    private var sourcedAuthor: String? = null
    private var http = FakeImageHttp()

    private fun candidate(license: String): StockImageCandidate =
        StockImageCandidate(
            id = license,
            bank = "bank",
            title = "Forest",
            author = "Alice",
            sourcePageUrl = "https://page/$license",
            downloadUrl = "https://img/$license.png",
            width = 100,
            height = 100,
            license = ImageLicense.fromCode(license),
        )

    @Given("an image bank candidate with license {string} and another with {string}")
    fun candidates(
        first: String,
        second: String,
    ) {
        candidates.clear()
        candidates += candidate(first)
        candidates += candidate(second)
    }

    @When("I search the bank for {string}")
    fun search(text: String) {
        val bank =
            object : ImageBank {
                override val id: String = "bank"

                override fun search(query: ImageSourceQuery): List<StockImageCandidate> = candidates

                override fun download(candidate: StockImageCandidate): ByteArray = byteArrayOf(1)
            }
        val sourced = ImageSourcer(listOf(bank)).source(ImageSourceQuery(text))
        sourcedLicense = sourced.candidate.license
    }

    @Then("the sourced candidate license is {string}")
    fun sourcedLicenseIs(license: String) {
        assertEquals(ImageLicense.valueOf(license), sourcedLicense)
    }

    @Given("an openverse result for {string} with license {string}")
    fun openverseResult(
        text: String,
        license: String,
    ) {
        http = FakeImageHttp()
        http.enqueue(
            jsonResponse(
                """
                {"results":[{"id":"1","title":"$text","creator":"Alice","url":"https://img/1.png",
                  "foreign_landing_url":"https://page/1","width":100,"height":100,
                  "license":"$license","license_url":"https://cc/$license"}]}
                """.trimIndent(),
            ),
        )
        http.enqueue(imageResponse(byteArrayOf(1, 2, 3), "image/png"))
    }

    @When("I source from openverse for {string}")
    fun sourceOpenverse(text: String) {
        val openverse = OpenverseImageBank(http)
        val sourced = ImageSourcer(listOf(openverse)).source(ImageSourceQuery(text, ImagePurpose.OG_CARD))
        sourcedBank = sourced.candidate.bank
        sourcedAuthor = sourced.candidate.author
    }

    @Then("the sourced image comes from bank {string}")
    fun bankIs(bank: String) {
        assertEquals(bank, sourcedBank)
    }

    @Then("the attribution author is {string}")
    fun authorIs(author: String) {
        assertEquals(author, sourcedAuthor)
    }
}
