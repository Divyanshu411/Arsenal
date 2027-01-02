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
        // Up to fifty options forty times over, after as many turns as the longest spin makes.
        for (i in 0 until 2000) for (j in listOf(-0.45f, 0f, 0.45f))
            assertEquals(i, indexAt(targetRotation(359.5f, i, 2000, 27, j), 2000))
        for (n in 2..100) for (i in 0 until n) for (j in listOf(-0.45f, 0f, 0.45f))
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

    @Test fun aSpinRunsFromStartToStopAlwaysSlowing() {
        val steps = (0..100).map { spinProgress(it / 100f) }
        assertEquals(0f, steps.first(), 0f)
        assertEquals(1f, steps.last(), 0f)
        val moves = steps.zipWithNext { a, b -> b - a }
        assertTrue(moves.all { it >= 0f })
        assertTrue(moves.zipWithNext().all { (a, b) -> b <= a + 1e-6f })
    }

    @Test fun aSpinKeepsItsSpeedWellIntoTheSpin() {
        val opening = spinProgress(0.01f) - spinProgress(0f)
        val halfway = spinProgress(0.505f) - spinProgress(0.495f)
        assertTrue(halfway > opening * 0.55f)
    }

    @Test fun spinLengthIsChosenFromFiveNamedSteps() {
        assertEquals(listOf("Quick", "Short", "Medium", "Long", "Epic"), SpinLength.entries.map { it.label })
        assertEquals(listOf(2, 4, 7, 9, 12), SpinLength.entries.map { it.seconds })
    }

    @Test fun aSavedSpinLengthTakesTheNearestName() {
        assertEquals(SpinLength.QUICK, SpinLength.of(2))
        assertEquals(SpinLength.MEDIUM, SpinLength.of(6))
        assertEquals(SpinLength.LONG, SpinLength.of(10))
        assertEquals(SpinLength.EPIC, SpinLength.of(12))
    }

    @Test fun theCreepTakesTheLastFiveSeconds() {
        val wheel = Wheel("w", "Lunch", listOf("Ramen", "Tacos"))
        val distance = wheel.turns() * 360f
        fun left(millis: Int) = distance * (1f - spinProgress(1f - millis.toFloat() / wheel.spinMillis()))
        // Under half a turn a second from five seconds out.
        assertTrue(left(5000) - left(4000) < 180f)
    }

    @Test fun aSpinCrawlsToItsStop() {
        val wheel = Wheel("w", "Lunch", listOf("Ramen", "Tacos"))
        val distance = wheel.turns() * 360f
        fun left(millis: Int) = distance * (1f - spinProgress(1f - millis.toFloat() / wheel.spinMillis()))
        assertTrue(left(3000) in 90f..360f)
        assertTrue(left(1000) > 4f)
    }

    @Test fun wheelsSurviveASaveAndLoad() {
        val data = AppData(wheels = listOf(Wheel("w", "Lunch", listOf("Ramen", "Tacos"))))
        assertEquals(data, decode(encode(data)))
    }
}
