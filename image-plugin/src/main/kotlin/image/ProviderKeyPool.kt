package image

import java.util.concurrent.atomic.AtomicInteger

/** A pool of API keys (`BASE`, `BASE_1`..`BASE_9`) served round-robin. */
public class ProviderKeyPool(
    keys: List<String>,
) {
    private val keys: List<String> = keys.filter { it.isNotBlank() }
    private val cursor = AtomicInteger(0)

    public val isEmpty: Boolean get() = keys.isEmpty()

    public val size: Int get() = keys.size

    public fun next(): String? {
        if (keys.isEmpty()) return null
        val index = Math.floorMod(cursor.getAndIncrement(), keys.size)
        return keys[index]
    }

    public companion object {
        private const val MAX_NUMBERED_KEYS = 9

        public fun fromEnv(
            baseName: String,
            env: (String) -> String?,
        ): ProviderKeyPool {
            val collected = mutableListOf<String>()
            env(baseName)?.takeIf { it.isNotBlank() }?.let { collected += it }
            for (index in 1..MAX_NUMBERED_KEYS) {
                env("${baseName}_$index")?.takeIf { it.isNotBlank() }?.let { collected += it }
            }
            return ProviderKeyPool(collected)
        }
    }
}
