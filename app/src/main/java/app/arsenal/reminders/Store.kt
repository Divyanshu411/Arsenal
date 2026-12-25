package app.arsenal.reminders

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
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

    /** False when the change could not be saved; it is then not applied. */
    @Synchronized
    fun update(f: (AppData) -> AppData): Boolean {
        if (damaged) return false
        return write(f(state.value))
    }

    /** For a confirmed import, which may replace a damaged file. */
    @Synchronized
    fun replace(next: AppData): Boolean {
        if (!write(next)) return false
        damaged = false
        return true
    }

    private fun write(next: AppData): Boolean {
        val temp = File(file.path + ".tmp")
        try {
            // Forced to disk before it takes the old file's place.
            FileOutputStream(temp).use {
                it.write(encode(next).toByteArray())
                it.fd.sync()
            }
            Files.move(temp.toPath(), file.toPath(), ATOMIC_MOVE, REPLACE_EXISTING)
        } catch (e: IOException) {
            temp.delete()
            return false
        }
        state.value = next
        return true
    }
}
