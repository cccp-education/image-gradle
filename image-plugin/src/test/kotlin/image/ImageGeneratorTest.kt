package image

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertSame
import kotlin.test.assertTrue

class ImageGeneratorTest {
    private val request = ImageRequest.forPurpose("a red fox", ImagePurpose.OG_CARD)

    private class StubProvider(
        override val id: String,
        private val result: (ImageRequest) -> ImageAsset,
        private val calls: MutableList<String>,
    ) : ImageProvider {
        override fun generate(request: ImageRequest): ImageAsset {
            calls += id
            return result(request)
        }
    }

    private fun asset(provider: String): ImageAsset =
        ImageAsset(
            ImageFormat.PNG,
            ImageDimensions.ogCard(),
            byteArrayOf(9),
            provider,
            "a red fox",
        )

    @Test
    fun `the first successful provider wins and the rest are not called`() {
        val calls = mutableListOf<String>()
        val first = asset("first")
        val generator =
            ImageGenerator(
                listOf(
                    StubProvider("first", { first }, calls),
                    StubProvider("second", { asset("second") }, calls),
                ),
            )
        assertSame(first, generator.generate(request))
        assertEquals(listOf("first"), calls)
    }

    @Test
    fun `a failing provider falls back to the next one`() {
        val calls = mutableListOf<String>()
        val second = asset("second")
        val generator =
            ImageGenerator(
                listOf(
                    StubProvider("first", { throw ImageGenerationException("boom") }, calls),
                    StubProvider("second", { second }, calls),
                ),
            )
        assertSame(second, generator.generate(request))
        assertEquals(listOf("first", "second"), calls)
    }

    @Test
    fun `all providers failing reports every failure`() {
        val calls = mutableListOf<String>()
        val generator =
            ImageGenerator(
                listOf(
                    StubProvider("first", { throw ImageGenerationException("boom") }, calls),
                    StubProvider("second", { throw ImageGenerationException("bam") }, calls),
                ),
            )
        val error = assertFailsWith<ImageGenerationException> { generator.generate(request) }
        assertTrue(error.message!!.contains("first: boom"))
        assertTrue(error.message!!.contains("second: bam"))
    }

    @Test
    fun `an empty provider list fails explicitly`() {
        val generator = ImageGenerator(emptyList())
        assertFailsWith<ImageGenerationException> { generator.generate(request) }
    }

    @Test
    fun `the budget caps the number of attempts`() {
        val calls = mutableListOf<String>()
        val generator =
            ImageGenerator(
                listOf(
                    StubProvider("first", { throw ImageGenerationException("boom") }, calls),
                    StubProvider("second", { throw ImageGenerationException("boom") }, calls),
                ),
                ImageBudget(1),
            )
        val error = assertFailsWith<ImageGenerationException> { generator.generate(request) }
        assertEquals(listOf("first"), calls)
        assertTrue(error.message!!.contains("budget exhausted"))
    }
}
