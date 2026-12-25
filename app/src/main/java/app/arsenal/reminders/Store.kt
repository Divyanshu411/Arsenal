package app.arsenal.reminders

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING

/** The one JSON file holding everything. A file that cannot be read is left as it is. */
class Store(private val file: File) {
    var damaged = false
        private set

    private val state = MutableStateFlow(load())
    val data: StateFlow<AppData> = state.asStateFlow()

    private fun load(): AppData {
        if (!file.exists()) return AppData()
        val loaded = runCatching { decode(file.readText()) }.getOrNull()
        damaged = loaded == null
        return loaded ?: AppData()
    }

    @Synchronized
    fun update(f: (AppData) -> AppData) {
        if (damaged) return
        write(f(state.value))
    }

    /** For a confirmed import, which may replace a damaged file. */
    @Synchronized
    fun replace(next: AppData) {
        write(next)
        damaged = false
    }

    private fun write(next: AppData) {
        val temp = File(file.path + ".tmp")
        temp.writeText(encode(next))
        Files.move(temp.toPath(), file.toPath(), ATOMIC_MOVE, REPLACE_EXISTING)
        state.value = next
    }
}
