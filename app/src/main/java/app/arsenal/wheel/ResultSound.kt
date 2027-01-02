package app.arsenal.wheel

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/** Samples a second of the result sounds, which are made here so none has to be shipped. */
const val SOUND_RATE = 22_050
private const val LOUDEST = 28_000f
private const val HARMONICS = 6

/**
 * Adds a brassy note to the mix. [bright] is how strong each harmonic is beside the one below it,
 * at so many seconds into the note; moving it is what makes a horn say "wah".
 */
private fun FloatArray.note(
    from: Float,
    length: Float,
    pitch: (Float) -> Float,
    bright: (Float) -> Float,
    fade: (Float) -> Float = { 1f },
) {
    val first = (from * SOUND_RATE).toInt()
    val count = (length * SOUND_RATE).toInt()
    var phase = 0.0
    for (i in 0 until count) {
        if (first + i >= size) break
        val t = i.toFloat() / SOUND_RATE
        phase += 2 * PI * pitch(t) / SOUND_RATE
        // A soft start and end, so no note clicks.
        val edge = min(1f, min(t / 0.02f, (length - t) / 0.08f)).coerceAtLeast(0f)
        val shine = bright(t)
        var sum = 0f
        var strength = 1f
        for (n in 1..HARMONICS) {
            sum += strength / n * sin(n * phase).toFloat()
            strength *= shine
        }
        this[first + i] += sum * edge * fade(t)
    }
}

/** "Ta-daa": a short pickup, then a bright major chord that rings out. */
private fun tada() = FloatArray((1.4f * SOUND_RATE).toInt()).apply {
    for (hz in listOf(392f, 587.3f)) note(0f, 0.14f, { hz }, { 0.8f })
    for (hz in listOf(523.3f, 659.3f, 784f, 1046.5f)) {
        note(0.17f, 1.23f, { hz }, { 0.8f }, { exp(-1.6f * it) })
    }
}

/** The sad trombone: three falling "wah"s and a long wobbling one that sags. */
private fun sadHorn() = FloatArray((2.3f * SOUND_RATE).toInt()).apply {
    fun wah(t: Float) = 0.25f + 0.65f * sin(PI.toFloat() * min(1f, t / 0.3f))
    listOf(293.7f, 277.2f, 261.6f).forEachIndexed { i, hz ->
        note(i * 0.4f, 0.37f, { hz }, ::wah)
    }
    note(
        1.2f, 1.1f,
        // Down a semitone over its length, with a vibrato that widens.
        { 246.9f * 2f.pow(-it / 13f) * (1f + 0.025f * min(1f, it / 0.5f) * sin(2 * PI.toFloat() * 5.5f * it)) },
        { 0.35f + 0.4f * abs(sin(PI.toFloat() * 2.75f * it)) },
        { 1f - 0.5f * it / 1.1f },
    )
}

/** The sound as 16-bit mono samples at [SOUND_RATE]; none for [WheelSound.OFF]. */
fun resultSamples(sound: WheelSound): ShortArray {
    val mix = when (sound) {
        WheelSound.TADA -> tada()
        WheelSound.SAD_HORN -> sadHorn()
        WheelSound.OFF -> return ShortArray(0)
    }
    val gain = LOUDEST / mix.maxOf { abs(it) }
    return ShortArray(mix.size) { (mix[it] * gain).toInt().toShort() }
}

/** Plays the result sounds on the media volume. */
class ResultSounds {
    private val tracks = mutableMapOf<WheelSound, AudioTrack>()

    /** Makes the sound ahead of time, so landing does not wait for it. */
    suspend fun ready(sound: WheelSound) {
        if (sound == WheelSound.OFF || sound in tracks) return
        val samples = withContext(Dispatchers.Default) { resultSamples(sound) }
        if (sound !in tracks) tracks[sound] = track(samples)
    }

    fun play(sound: WheelSound) {
        tracks.values.forEach { it.stop() }
        if (sound == WheelSound.OFF) return
        val track = tracks.getOrPut(sound) { track(resultSamples(sound)) }
        track.reloadStaticData()
        track.play()
    }

    fun release() {
        tracks.values.forEach { it.release() }
        tracks.clear()
    }

    private fun track(samples: ShortArray): AudioTrack = AudioTrack.Builder()
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build(),
        )
        .setAudioFormat(
            AudioFormat.Builder()
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setSampleRate(SOUND_RATE)
                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                .build(),
        )
        .setTransferMode(AudioTrack.MODE_STATIC)
        .setBufferSizeInBytes(samples.size * 2)
        .build()
        .apply { write(samples, 0, samples.size) }
}

/** The player for this screen, with the [chosen] sounds already made. */
@Composable
fun rememberResultSounds(chosen: Set<WheelSound>): ResultSounds {
    val sounds = remember { ResultSounds() }
    DisposableEffect(sounds) { onDispose { sounds.release() } }
    LaunchedEffect(chosen) { chosen.forEach { sounds.ready(it) } }
    return sounds
}
