package app.arsenal.reminders

import app.arsenal.reminders.DoseStatus.SKIPPED
import app.arsenal.reminders.DoseStatus.TAKEN
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

private fun at(s: String) = LocalDateTime.parse(s)

class RepeatReminderTest {
    private val schedule = Schedule(listOf(540, 1260), since = "2026-01-02T00:00")
    private val data = AppData(medicines = listOf(Medicine("m", "A", schedule = schedule)))
    private val morning = Dose("m", at("2026-01-02T09:00"))
    private val evening = Dose("m", at("2026-01-02T21:00"))

    /** What one alarm does: announce, then remember what rang. Returns the doses that rang. */
    private fun ring(d: AppData, last: String, now: String): Pair<AppData, List<Dose>> {
        val due = catchUp(d, at(last), at(now))
        val after = rang(d, due, at(now)).copy(lastFired = now)
        return after to due.filterIsInstance<Due.DoseDue>().map { it.dose }
    }

    private val rungAtNine = ring(data, "2026-01-02T08:00", "2026-01-02T09:00").first

    @Test fun anUnansweredDoseRingsAgainFiveMinutesLater() {
        assertEquals(at("2026-01-02T09:05"), nextAlarm(rungAtNine, at("2026-01-02T09:00")))
        val (again, rung) = ring(rungAtNine, "2026-01-02T09:00", "2026-01-02T09:05")
        assertEquals(listOf(morning), rung)
        assertEquals(at("2026-01-02T09:10"), nextAlarm(again, at("2026-01-02T09:05")))
    }

    @Test fun nothingRingsBetweenTheRepeats() =
        assertEquals(emptyList<Dose>(), ring(rungAtNine, "2026-01-02T09:00", "2026-01-02T09:03").second)

    @Test fun takenStopsTheRepeats() {
        val taken = record(rungAtNine, morning, TAKEN, at("2026-01-02T09:02"))
        assertEquals(emptyList<Dose>(), ring(taken, "2026-01-02T09:02", "2026-01-02T09:05").second)
        assertEquals(at("2026-01-02T21:00"), nextAlarm(taken, at("2026-01-02T09:02")))
    }

    @Test fun skippedStopsTheRepeats() {
        val skipped = record(rungAtNine, morning, SKIPPED, at("2026-01-02T09:02"))
        assertEquals(emptyList<Dose>(), ring(skipped, "2026-01-02T09:02", "2026-01-02T09:05").second)
    }

    @Test fun snoozeWaitsFifteenMinutesThenRepeatsAgain() {
        val snoozed = snooze(rungAtNine, morning, at("2026-01-02T09:02"))
        assertEquals(at("2026-01-02T09:17"), nextAlarm(snoozed, at("2026-01-02T09:02")))
        assertEquals(emptyList<Dose>(), ring(snoozed, "2026-01-02T09:02", "2026-01-02T09:05").second)

        val (rungAgain, rung) = ring(snoozed, "2026-01-02T09:05", "2026-01-02T09:17")
        assertEquals(listOf(morning), rung)
        assertEquals(at("2026-01-02T09:22"), nextAlarm(rungAgain, at("2026-01-02T09:17")))
    }

    @Test fun repeatsGoOnForHours() =
        assertEquals(listOf(morning), ring(rungAtNine, "2026-01-02T09:00", "2026-01-02T20:00").second)

    @Test fun theNextDoseTakesOver() {
        val (after, rung) = ring(rungAtNine, "2026-01-02T20:55", "2026-01-02T21:00")
        assertEquals(listOf(evening), rung)
        assertEquals(listOf(evening), ring(after, "2026-01-02T21:00", "2026-01-02T21:05").second)
    }

    @Test fun theNextDoseAlsoEndsAnOlderSnooze() {
        val snoozed = snooze(rungAtNine, morning, at("2026-01-02T20:55"))
        val (after, rung) = ring(snoozed, "2026-01-02T20:55", "2026-01-02T21:00")
        assertEquals(listOf(evening), rung)
        assertEquals(listOf(evening), ring(after, "2026-01-02T21:00", "2026-01-02T21:10").second)
    }

    @Test fun onlyTheNewestMissedDoseRingsAfterThePhoneWasOff() =
        assertEquals(listOf(evening), ring(data, "2026-01-02T08:00", "2026-01-02T21:00").second)

    @Test fun eachMedicineRepeatsOnItsOwn() {
        val two = data.copy(medicines = data.medicines + Medicine("n", "B", schedule = schedule))
        val rungBoth = ring(two, "2026-01-02T08:00", "2026-01-02T09:00").first
        val oneTaken = record(rungBoth, morning, TAKEN, at("2026-01-02T09:02"))
        assertEquals(
            listOf(Dose("n", at("2026-01-02T09:00"))),
            ring(oneTaken, "2026-01-02T09:02", "2026-01-02T09:05").second,
        )
    }

    @Test fun aRemovedReminderStopsRepeating() {
        val removed = removeReminder(rungAtNine, "m")
        assertEquals(emptyList<Dose>(), ring(removed, "2026-01-02T09:00", "2026-01-02T09:05").second)
        assertEquals(null, nextAlarm(removed, at("2026-01-02T09:00")))
    }

    @Test fun aChangedTimeStopsTheOldRepeat() {
        val moved = data.medicines.single().copy(schedule = Schedule(listOf(600), since = "2026-01-02T09:02"))
        val changed = rungAtNine.copy(medicines = listOf(moved))
        assertEquals(emptyList<Dose>(), ring(changed, "2026-01-02T09:02", "2026-01-02T09:05").second)
    }

    @Test fun aFinishedMedicineStopsRepeating() {
        val done = finish(rungAtNine, "m")
        assertEquals(emptyList<Dose>(), ring(done, "2026-01-02T09:00", "2026-01-02T09:05").second)
    }

    @Test fun undoStartsTheRepeatsAgain() {
        val taken = record(rungAtNine, morning, TAKEN, at("2026-01-02T09:02"))
        val undone = unmark(taken, morning, at("2026-01-02T10:00"))
        assertEquals(at("2026-01-02T10:05"), nextAlarm(undone, at("2026-01-02T10:00")))
    }

    @Test fun undoOfAReplacedDoseStaysQuiet() {
        val taken = record(rungAtNine, morning, TAKEN, at("2026-01-02T09:02"))
        val rungEvening = ring(taken, "2026-01-02T20:55", "2026-01-02T21:00").first
        val undone = unmark(rungEvening, morning, at("2026-01-02T21:01"))
        assertEquals(listOf(evening), ring(undone, "2026-01-02T21:01", "2026-01-02T21:10").second)
    }

    @Test fun dosesPastBeforeTheUpdateStayQuiet() =
        assertEquals(at("2026-01-02T21:00"), nextAlarm(data.copy(lastFired = "2026-01-02T12:00"), at("2026-01-02T12:00")))

    @Test fun repeatsSurviveSaving() = assertTrue(decode(encode(rungAtNine)) == rungAtNine && rungAtNine.nags.isNotEmpty())
}
