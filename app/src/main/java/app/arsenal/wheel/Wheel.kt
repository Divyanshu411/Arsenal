package app.arsenal.wheel

import kotlinx.serialization.Serializable
import java.security.SecureRandom
import java.util.Random

const val MIN_OPTIONS = 2
const val MAX_OPTIONS = 20

@Serializable
data class Wheel(val id: String, val name: String, val options: List<String>)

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
