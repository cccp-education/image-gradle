package image

import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.time.LocalDate
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ImageBudgetStoreTest {
    @TempDir
    lateinit var tempDir: File

    @Test
    fun `budget usage persists across instances for the same day`() {
        val file = File(tempDir, "budget.txt")
        val day = { LocalDate.of(2027, 1, 2) }
        val first = ImageBudget(2, FileImageBudgetStore(file), day)
        assertTrue(first.tryConsume())
        assertTrue(first.tryConsume())
        assertFalse(first.tryConsume())

        val second = ImageBudget(2, FileImageBudgetStore(file), day)

        assertEquals(2, second.usedCount)
        assertEquals(0, second.remaining)
        assertFalse(second.tryConsume())
    }

    @Test
    fun `a new day resets the persisted budget`() {
        val file = File(tempDir, "budget.txt")
        FileImageBudgetStore(file).writeUsed("2027-01-02", 5)

        val budget = ImageBudget(2, FileImageBudgetStore(file)) { LocalDate.of(2027, 1, 3) }

        assertEquals(0, budget.usedCount)
        assertTrue(budget.tryConsume())
        assertEquals(1, budget.usedCount)
    }

    @Test
    fun `a corrupt budget file resets to zero`() {
        val file = File(tempDir, "budget.txt")
        file.writeText("garbage")

        val budget = ImageBudget(2, FileImageBudgetStore(file)) { LocalDate.of(2027, 1, 2) }

        assertEquals(0, budget.usedCount)
        assertTrue(budget.tryConsume())
    }
}
