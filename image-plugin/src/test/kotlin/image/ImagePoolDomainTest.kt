package image

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ImageCacheKeyTest {
    private val request = ImageRequest.forPurpose("a red fox", ImagePurpose.OG_CARD, seed = 42L)

    @Test
    fun `the same request provider and model produce the same key`() {
        val first = ImageCacheKey.forRequest(request, "fal", "fal-ai/flux/schnell")
        val second = ImageCacheKey.forRequest(request, "fal", "fal-ai/flux/schnell")
        assertEquals(first, second)
    }

    @Test
    fun `a different provider changes the key`() {
        val pollinations = ImageCacheKey.forRequest(request, "pollinations", "flux")
        val fal = ImageCacheKey.forRequest(request, "fal", "flux")
        assertNotEquals(pollinations, fal)
    }

    @Test
    fun `a different model changes the key`() {
        val schnell = ImageCacheKey.forRequest(request, "fal", "fal-ai/flux/schnell")
        val dev = ImageCacheKey.forRequest(request, "fal", "fal-ai/flux/dev")
        assertNotEquals(schnell, dev)
    }

    @Test
    fun `a different seed changes the key`() {
        val seeded = ImageCacheKey.forRequest(request, "fal", "fal-ai/flux/schnell")
        val unseeded =
            ImageCacheKey.forRequest(
                ImageRequest.forPurpose("a red fox", ImagePurpose.OG_CARD),
                "fal",
                "fal-ai/flux/schnell",
            )
        assertNotEquals(seeded, unseeded)
    }

    @Test
    fun `blank provider or model is rejected`() {
        assertFailsWith<IllegalArgumentException> {
            ImageCacheKey.forRequest(request, " ", "model")
        }
        assertFailsWith<IllegalArgumentException> {
            ImageCacheKey.forRequest(request, "fal", " ")
        }
    }

    @Test
    fun `sha256 is deterministic hex`() {
        val digest = ImageCacheKey.sha256("a", "b")
        assertEquals(64, digest.length)
        assertTrue(digest.all { it in "0123456789abcdef" })
        assertEquals(digest, ImageCacheKey.sha256("a", "b"))
        assertNotEquals(digest, ImageCacheKey.sha256("b", "a"))
    }
}

class ProviderKeyPoolTest {
    @Test
    fun `keys are read from the base name and numbered pool`() {
        val env =
            mapOf(
                "FAL_KEY" to "base",
                "FAL_KEY_1" to "one",
                "FAL_KEY_2" to "two",
                "FAL_KEY_3" to " ",
                "FAL_KEY_4" to "",
            )
        val pool = ProviderKeyPool.fromEnv("FAL_KEY") { env[it] }
        assertEquals(3, pool.size)
        assertFalse(pool.isEmpty)
    }

    @Test
    fun `keys rotate round-robin`() {
        val pool = ProviderKeyPool(listOf("a", "b", "c"))
        assertEquals(listOf("a", "b", "c", "a", "b"), List(5) { pool.next() })
    }

    @Test
    fun `an empty pool returns null`() {
        val pool = ProviderKeyPool(emptyList())
        assertTrue(pool.isEmpty)
        assertNull(pool.next())
    }

    @Test
    fun `blank keys are ignored`() {
        val pool = ProviderKeyPool(listOf(" ", "", "only"))
        assertEquals(1, pool.size)
        assertEquals("only", pool.next())
    }
}

class ImageBudgetTest {
    @Test
    fun `budget is consumed until exhausted`() {
        val budget = ImageBudget(2)
        assertEquals(2, budget.remaining)
        assertTrue(budget.tryConsume())
        assertTrue(budget.tryConsume())
        assertFalse(budget.tryConsume())
        assertEquals(2, budget.usedCount)
        assertEquals(0, budget.remaining)
    }

    @Test
    fun `a zero budget never consumes`() {
        val budget = ImageBudget(0)
        assertFalse(budget.tryConsume())
        assertEquals(0, budget.usedCount)
    }

    @Test
    fun `a negative limit is rejected`() {
        assertFailsWith<IllegalArgumentException> { ImageBudget(-1) }
    }
}
