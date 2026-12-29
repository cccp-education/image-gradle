package image

import java.util.concurrent.atomic.AtomicInteger

/** Daily generation budget shared by the provider pool. */
public class ImageBudget(
    public val dailyLimit: Int,
) {
    private val used = AtomicInteger(0)

    init {
        require(dailyLimit >= 0) { "dailyLimit must not be negative: $dailyLimit" }
    }

    public val usedCount: Int get() = used.get()

    public val remaining: Int get() = (dailyLimit - used.get()).coerceAtLeast(0)

    public fun tryConsume(): Boolean {
        while (true) {
            val current = used.get()
            if (current >= dailyLimit) return false
            if (used.compareAndSet(current, current + 1)) return true
        }
    }
}
