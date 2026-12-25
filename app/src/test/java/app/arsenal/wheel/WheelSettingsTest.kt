package app.arsenal.wheel

import app.arsenal.reminders.AppData
import app.arsenal.reminders.decode
import app.arsenal.reminders.encode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WheelSettingsTest {
    private fun wheel(n: Int, repeats: Int = 1) = Wheel("w", "W", List(n) { "o$it" }, repeats = repeats)

    @Test fun neighbouringSlicesDifferInColour() {
        for (n in 2..MAX_OPTIONS) {
            val w = wheel(n)
            for (i in 0 until n) assertNotEquals("$n options", w.colorIndex(i), w.colorIndex((i + 1) % n))
        }
    }

    @Test fun chosenColourStaysWithItsOption() {
        val w = wheel(3).recolored(2, 6).without(0)
        assertEquals(listOf("o1", "o2"), w.options)
        assertEquals(6, w.colorIndex(1))
    }

    @Test fun addingAnOptionLeavesTheOtherColours() {
        var w = wheel(0)
        repeat(8) { w = w.withOption("o$it") }
        val before = List(8) { w.colorIndex(it) }
        assertEquals(before, w.withOption("new").let { n -> List(8) { n.colorIndex(it) } })
    }

    @Test fun repeatsGoRoundTheOptions() {
        assertEquals(listOf(0, 1, 2, 0, 1, 2), wheel(3, repeats = 2).slices())
    }

    @Test fun repeatsNeverMakeTooManySlices() {
        for (n in 2..MAX_OPTIONS) assertTrue(wheel(n, repeats = 99).slices().size <= MAX_SLICES)
        assertEquals(10, wheel(2, repeats = 99).slices().size / 2)
    }

    @Test fun aWheelHoldsFiftyOptionsAndAHundredSlices() {
        assertEquals(50, MAX_OPTIONS)
        assertEquals(100, wheel(50, repeats = 2).slices().size)
    }

    @Test fun textSizeSurvivesASaveAndLoad() {
        val data = AppData(wheels = listOf(wheel(2).copy(textSize = 5)))
        assertEquals(5, decode(encode(data))!!.wheels.single().textSize)
    }

    @Test fun longerAndFasterSpinsTurnMore() {
        assertEquals(5, wheel(2).turns())
        assertTrue(wheel(2).copy(seconds = 8).turns() > wheel(2).turns())
        assertTrue(wheel(2).copy(speed = 5).turns() > wheel(2).turns())
        assertEquals(2, wheel(2).copy(seconds = 2, speed = 1).turns())
    }

    @Test fun settingsSurviveASaveAndLoad() {
        val data = AppData(wheels = listOf(wheel(2).recolored(0, 7).copy(repeats = 3, seconds = 9, speed = 1)))
        assertEquals(data, decode(encode(data)))
    }
}
