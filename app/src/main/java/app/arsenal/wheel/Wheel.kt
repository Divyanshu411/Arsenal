package app.arsenal.wheel

import kotlinx.serialization.Serializable
import java.security.SecureRandom
import java.util.Random
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

const val MIN_OPTIONS = 2
const val MAX_OPTIONS = 50
private const val MAX_REPEATS = 40
const val DEFAULT_SECONDS = 12
const val DEFAULT_SPEED = 5
/** Names at 100% are drawn this much over their slice's own size. */
private const val NAME_SIZE = 1.875f
/** Colours handed out on their own; the rest of the palette is only picked by hand. */
private const val AUTO_COLORS = 6

/** What is heard when the wheel lands. */
@Serializable
enum class WheelSound(val label: String) { TADA("Tada"), SAD_HORN("Sad horn"), OFF("Off") }

@Serializable
data class Wheel(
    val id: String,
    val name: String,
    val options: List<String>,
    /** A palette place for each option; missing ones are given out in turn. */
    val colors: List<Int> = emptyList(),
    /** The most there are, unless turned down. */
    val repeats: Int = MAX_REPEATS,
    val seconds: Int = DEFAULT_SECONDS,
    /** 1 slow to 5 fast. */
    val speed: Int = DEFAULT_SPEED,
    /** 1 small to 7 large; 3 is the normal size. */
    val textSize: Int = 3,
    val sound: WheelSound = WheelSound.TADA,
    /** A sound of its own for an option; the others have [sound]. */
    val sounds: List<WheelSound?> = emptyList(),
    /** Spins that ran to a pick. */
    val spins: Int = 0,
    /** When the last of them ended, in epoch milliseconds. */
    val lastSpun: Long? = null,
)

fun Wheel.spun(at: Long): Wheel = copy(spins = spins + 1, lastSpun = at)

/** How much [Wheel.textSize] enlarges the names: a half to double. */
fun wheelTextScale(size: Int): Float = (size.coerceIn(1, 7) + 1) * 0.25f

/** A saved wheel moved to today's settings. */
fun Wheel.withDefaultSettings(): Wheel =
    copy(repeats = MAX_REPEATS, seconds = DEFAULT_SECONDS, speed = DEFAULT_SPEED, textSize = 3)

/** The names' size in sp, on slices [slice] degrees wide. */
fun wheelFontSize(slice: Float, textSize: Int): Float =
    // Twice the slice's degrees is about as tall as a name can be without running into the next.
    min((slice * 0.45f).coerceIn(7f, 16f) * NAME_SIZE * wheelTextScale(textSize), slice * 2f)

fun Wheel.colorIndex(option: Int): Int = colors.getOrNull(option)
    ?: (option % AUTO_COLORS).let { if (it == 0 && option > 0 && option == options.lastIndex) 1 else it }

private fun Wheel.allColors() = options.indices.map { colorIndex(it) }

fun Wheel.withOption(option: String): Wheel {
    val now = allColors()
    val next = (0 until AUTO_COLORS).map { (now.size + it) % AUTO_COLORS }
        .first { it != now.firstOrNull() && it != now.lastOrNull() }
    return copy(options = options + option, colors = now + next)
}

fun Wheel.without(option: Int): Wheel = copy(
    options = options.filterIndexed { i, _ -> i != option },
    colors = allColors().filterIndexed { i, _ -> i != option },
    sounds = sounds.filterIndexed { i, _ -> i != option },
)

fun Wheel.recolored(option: Int, color: Int): Wheel =
    copy(colors = allColors().mapIndexed { i, old -> if (i == option) color else old })

fun Wheel.soundFor(option: Int): WheelSound = sounds.getOrNull(option) ?: sound

fun Wheel.withSound(option: Int, sound: WheelSound): Wheel =
    copy(sounds = List(options.size) { if (it == option) sound else sounds.getOrNull(it) })

fun maxRepeats(options: Int): Int = if (options == 0) 1 else MAX_REPEATS

/** The option on each slice, going round the options as often as asked. */
fun Wheel.slices(): List<Int> =
    List(options.size * repeats.coerceIn(1, maxRepeats(options.size))) { it % options.size }

/** The spin lengths offered, by name. */
enum class SpinLength(val label: String, val seconds: Int) {
    QUICK("Quick", 2),
    SHORT("Short", 4),
    MEDIUM("Medium", 7),
    LONG("Long", 9),
    EPIC("Epic", 12);

    companion object {
        /** The nearest named length, for wheels saved with any number of seconds. */
        fun of(seconds: Int): SpinLength = entries.minBy { abs(it.seconds - seconds) }
    }
}

/** Whole turns before stopping. */
fun Wheel.turns(): Int = (seconds * speed * 0.45f).roundToInt().coerceAtLeast(2)

/** Added to the set spin length, for the wheel to crawl to its stop. */
private const val CRAWL_SECONDS = 3

fun Wheel.spinMillis(): Int = (seconds + CRAWL_SECONDS) * 1000

/** The higher, the longer a spin crawls at its end. */
private const val DRAG = 1.6f

/**
 * How much of a spin is behind at [time], both 0 to 1: it holds its speed off the flick, slows more
 * and more, then creeps to its stop.
 */
fun spinProgress(time: Float): Float {
    val left = 1f - time
    return 1f - left.pow(DRAG + 1f) * (1f + DRAG / 2f * time)
}

private val secure = SecureRandom()

fun pickIndex(count: Int, random: Random = secure): Int = random.nextInt(count)

/**
 * The rotation, clockwise in degrees, that leaves slice [index] under the top pointer after at
 * least [turns] more full turns. [jitter] in -0.45..0.45 of a slice moves it off the middle.
 */
fun targetRotation(current: Float, index: Int, count: Int, turns: Int, jitter: Float): Float {
    val slice = 360f / count
    val stop = (360f - (index + 0.5f + jitter) * slice).mod(360f)
    return current + turns * 360f + (stop - current.mod(360f)).mod(360f)
}

/** The slice under the top pointer; slice 0 starts at the top and they run clockwise. */
fun indexAt(rotation: Float, count: Int): Int =
    ((-rotation).mod(360f) / (360f / count)).toInt().coerceIn(0, count - 1)
