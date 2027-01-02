package image

import java.io.File

/**
 * File-backed [ImageBudgetStore] storing the last date and used count as
 * `yyyy-MM-dd=used`. A different date resets the counter to zero.
 */
public class FileImageBudgetStore(
    private val file: File,
) : ImageBudgetStore {
    override fun readUsed(date: String): Int {
        if (!file.isFile) return 0
        return runCatching {
            val parts = file.readText().trim().split("=")
            if (parts.size == 2 && parts[0] == date) parts[1].toInt() else 0
        }.getOrDefault(0)
    }

    override fun writeUsed(
        date: String,
        used: Int,
    ) {
        file.parentFile?.mkdirs()
        file.writeText("$date=$used")
    }
}
