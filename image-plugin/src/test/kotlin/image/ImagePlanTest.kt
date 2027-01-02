package image

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class ImagePlanTest {
    @Test
    fun `parses valid entries with defaults`() {
        val entries =
            ImagePlan.parse(
                """
                [
                  {"id":"hero","prompt":"a red fox"},
                  {"id":"og","prompt":"a forest","purpose":"OG_CARD","format":"PNG","width":1200,"height":630,"seed":7}
                ]
                """.trimIndent(),
            )

        assertEquals(2, entries.size)
        assertEquals("hero", entries[0].id)
        assertEquals("OG_CARD", entries[1].purpose)
        assertEquals(7L, entries[1].seed)
    }

    @Test
    fun `rejects duplicate ids`() {
        val error =
            assertFailsWith<ImageGenerationException> {
                ImagePlan.parse("""[{"id":"x","prompt":"a"},{"id":"x","prompt":"b"}]""")
            }
        assertTrue(error.message!!.contains("duplicate image plan id"))
    }

    @Test
    fun `rejects unsafe ids`() {
        val error =
            assertFailsWith<ImageGenerationException> {
                ImagePlan.parse("""[{"id":"../evil","prompt":"a"}]""")
            }
        assertTrue(error.message!!.contains("invalid image plan id"))
    }

    @Test
    fun `rejects width without height and empty plans`() {
        assertFailsWith<ImageGenerationException> {
            ImagePlan.parse("""[{"id":"x","prompt":"a","width":10}]""")
        }
        assertFailsWith<ImageGenerationException> { ImagePlan.parse("[]") }
    }

    @Test
    fun `rejects invalid JSON`() {
        assertFailsWith<ImageGenerationException> { ImagePlan.parse("not-json") }
    }
}
