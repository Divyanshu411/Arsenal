package app.arsenal.wheel

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import uk.akane.omni.R

/** Closer ticks than this run together into a buzz. */
private const val MIN_GAP_MS = 40L

/** The "tak" of a peg passing the pointer, on the media volume. */
class TickSound(context: Context) {
    private val pool = SoundPool.Builder()
        .setMaxStreams(4)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build(),
        )
        .build()
    private val sound = pool.load(context, R.raw.wheel_tick, 1)
    private var last = 0L

    /** Plays unless the last one was only just now, and says whether it did. */
    fun play(): Boolean {
        val now = SystemClock.elapsedRealtime()
        if (now - last < MIN_GAP_MS) return false
        last = now
        pool.play(sound, 1f, 1f, 1, 0, 1f)
        return true
    }

    fun release() = pool.release()
}

@Composable
fun rememberTickSound(): TickSound {
    val context = LocalContext.current.applicationContext
    val tickSound = remember { TickSound(context) }
    DisposableEffect(tickSound) { onDispose { tickSound.release() } }
    return tickSound
}
