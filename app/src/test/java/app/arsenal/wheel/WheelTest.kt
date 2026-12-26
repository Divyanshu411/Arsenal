package app.arsenal.wheel

import app.arsenal.reminders.AppData
import app.arsenal.reminders.decode
import app.arsenal.reminders.encode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random

class WheelTest {
    @Test fun stopsOnThePickedSlice() {
        for (n in 2..MAX_SLICES) for (i in 0 until n) for (j in listOf(-0.45f, 0f, 0.45f))
            assertEquals(i, indexAt(targetRotation(1234.5f, i, n, 3, j), n))
    }

    @Test fun alwaysTurnsForward() = assertTrue(targetRotation(1234.5f, 0, 6, 3, 0f) >= 1234.5f + 3 * 360f)

    @Test fun picksEverySliceAndNothingElse() {
        val random = Random(1)
        assertEquals((0..5).toSet(), List(300) { pickIndex(6, random) }.toSet())
    }

    @Test fun oldBackupHasNoWheels() = assertTrue(decode("""{"version":1}""")!!.wheels.isEmpty())

    @Test fun aSpinIsCountedAndTimed() {
        val twice = Wheel("w", "Lunch", listOf("Ramen", "Tacos")).spun(1_000).spun(2_000)
        assertEquals(2, twice.spins)
        assertEquals(2_000L, twice.lastSpun)
    }

    @Test fun wheelsSurviveASaveAndLoad() {
        val data = AppData(wheels = listOf(Wheel("w", "Lunch", listOf("Ramen", "Tacos"))))
        assertEquals(data, decode(encode(data)))
    }
}
