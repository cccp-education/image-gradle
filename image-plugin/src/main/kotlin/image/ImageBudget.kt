package image

import java.time.LocalDate
import java.util.concurrent.atomic.AtomicInteger

/** Persistent backing store for the daily generation budget. */
public interface ImageBudgetStore {
    /** Returns the number of attempts already consumed on [date] (`yyyy-MM-dd`). */
    public fun readUsed(date: String): Int

    /** Records [used] attempts consumed on [date]. */
    public fun writeUsed(
        date: String,
        used: Int,
    )
}

/** Daily generation budget shared by the provider pool. */
public class ImageBudget(
    public val dailyLimit: Int,
    private val store: ImageBudgetStore? = null,
    today: () -> LocalDate = { LocalDate.now() },
) {
    private val date: String = today().toString()
    private val used = AtomicInteger(store?.readUsed(date) ?: 0)

    init {
        require(dailyLimit >= 0) { "dailyLimit must not be negative: $dailyLimit" }
    }

    public val usedCount: Int get() = used.get()

    public val remaining: Int get() = (dailyLimit - used.get()).coerceAtLeast(0)

    public fun tryConsume(): Boolean {
        while (true) {
            val current = used.get()
            if (current >= dailyLimit) return false
            if (used.compareAndSet(current, current + 1)) {
                store?.writeUsed(date, current + 1)
                return true
            }
        }
    }

    /** Persists the current counter even when no attempt was consumed. */
    public fun persist() {
        store?.writeUsed(date, used.get())
    }
}
