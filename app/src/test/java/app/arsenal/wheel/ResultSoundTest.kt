package app.arsenal.wheel

import app.arsenal.reminders.AppData
import app.arsenal.reminders.decode
import app.arsenal.reminders.encode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class ResultSoundTest {
    private val heard = listOf(WheelSound.TADA, WheelSound.SAD_HORN)

    @Test fun eachSoundIsLoudShortAndEndsQuietly() {
        for (sound in heard) {
            val samples = resultSamples(sound)
            val seconds = samples.size.toFloat() / SOUND_RATE
            assertTrue("$sound lasts $seconds s", seconds in 0.8f..3f)
            val peak = samples.maxOf { abs(it.toInt()) }
            assertTrue("$sound peaks at $peak", peak in 16_000..32_000)
            assertTrue("$sound clicks at its end", abs(samples.last().toInt()) < 500)
        }
    }

    @Test fun theTwoSoundsDiffer() =
        assertFalse(resultSamples(WheelSound.TADA).contentEquals(resultSamples(WheelSound.SAD_HORN)))

    @Test fun offMakesNoSound() = assertEquals(0, resultSamples(WheelSound.OFF).size)

    @Test fun aWheelSavedBeforeSoundsGetsTheTada() {
        val old = """{"version":1,"wheels":[{"id":"w","name":"W","options":["a","b"]}]}"""
        assertEquals(WheelSound.TADA, decode(old)!!.wheels.single().sound)
    }

    @Test fun theChosenSoundSurvivesASaveAndLoad() {
        val data = AppData(wheels = listOf(Wheel("w", "W", listOf("a", "b"), sound = WheelSound.SAD_HORN)))
        assertEquals(data, decode(encode(data)))
    }
}
