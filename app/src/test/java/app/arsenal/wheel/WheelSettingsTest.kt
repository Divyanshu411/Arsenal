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

    @Test fun everyWheelRepeatsUpToFortyTimes() {
        assertEquals(80, wheel(2, repeats = 99).slices().size)
        assertEquals(400, wheel(10, repeats = 40).slices().size)
    }

    @Test fun aWheelHoldsFiftyOptionsAndTwoThousandSlices() {
        assertEquals(50, MAX_OPTIONS)
        assertEquals(2000, wheel(50, repeats = 40).slices().size)
    }

    @Test fun textSizeSurvivesASaveAndLoad() {
        val data = AppData(wheels = listOf(wheel(2).copy(textSize = 5)))
        assertEquals(5, decode(encode(data))!!.wheels.single().textSize)
    }

    @Test fun longerAndFasterSpinsTurnMore() {
        val middling = wheel(2).copy(seconds = 4, speed = 3)
        assertEquals(5, middling.turns())
        assertTrue(middling.copy(seconds = 8).turns() > middling.turns())
        assertTrue(middling.copy(speed = 5).turns() > middling.turns())
        assertEquals(2, wheel(2).copy(seconds = 2, speed = 1).turns())
    }

    @Test fun settingsSurviveASaveAndLoad() {
        val data = AppData(wheels = listOf(wheel(2).recolored(0, 7).copy(repeats = 3, seconds = 9, speed = 1)))
        assertEquals(data, decode(encode(data)))
    }

    @Test fun aNewWheelRepeatsSpinsAndSpeedsTheMost() {
        val w = Wheel("w", "W", listOf("a", "b", "c"))
        assertEquals(120, w.slices().size)
        assertEquals(12, w.seconds)
        assertEquals(5, w.speed)
        assertEquals(3, w.textSize)
    }

    @Test fun wheelsSavedBeforeMoveToTheNewSettings() {
        val old = """{"version":1,"wheels":[{"id":"w","name":"Lunch","options":["a","b"],"repeats":1,"seconds":4,"speed":3,"textSize":5,"spins":7}]}"""
        val w = decode(old)!!.wheels.single()
        assertEquals(listOf(40, 12, 5, 3, 7), listOf(w.repeats, w.seconds, w.speed, w.textSize, w.spins))
    }

    @Test fun settingsChosenAfterwardsAreKept() {
        val data = AppData(wheels = listOf(wheel(2).copy(repeats = 1, seconds = 4, speed = 3, textSize = 5)))
        assertEquals(data, decode(encode(data)))
    }

    @Test fun namesAt100PercentAreNearlyTwiceTheSliceSize() {
        assertEquals(30f, wheelFontSize(slice = 180f, textSize = 3), 0.01f)
        assertEquals(13.125f, wheelFontSize(slice = 10f, textSize = 3), 0.01f)
        assertEquals(60f, wheelFontSize(slice = 180f, textSize = 7), 0.01f)
    }

    @Test fun namesShrinkToStayInsideThinSlices() {
        assertEquals(4f, wheelFontSize(slice = 2f, textSize = 3), 0.01f)
        assertEquals(4f, wheelFontSize(slice = 2f, textSize = 7), 0.01f)
    }

    @Test fun anOptionSoundsLikeTheWheelUntilGivenItsOwn() {
        val w = wheel(3).copy(sound = WheelSound.SAD_HORN).withSound(1, WheelSound.OFF)
        assertEquals(
            listOf(WheelSound.SAD_HORN, WheelSound.OFF, WheelSound.SAD_HORN),
            List(3) { w.soundFor(it) },
        )
    }

    @Test fun aSoundStaysWithItsOption() {
        val w = wheel(3).withSound(2, WheelSound.SAD_HORN).without(0).withOption("new")
        assertEquals(listOf(WheelSound.TADA, WheelSound.SAD_HORN, WheelSound.TADA), List(3) { w.soundFor(it) })
    }

    @Test fun optionSoundsSurviveASaveAndLoad() {
        val data = AppData(wheels = listOf(wheel(2).withSound(1, WheelSound.SAD_HORN)))
        assertEquals(data, decode(encode(data)))
        assertEquals(WheelSound.SAD_HORN, decode(encode(data))!!.wheels.single().soundFor(1))
    }
}
