package app.arsenal.reminders

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

private fun at(s: String) = LocalDateTime.parse(s)
private fun day(s: String) = LocalDate.parse(s)

class ScheduleTest {
    private val twice = Schedule(listOf(540, 1260), since = "2026-01-01T14:00")
    private val data = AppData(medicines = listOf(Medicine("m", "A", schedule = twice)))
    private val every3 = Schedule(listOf(540), "2026-01-01T00:00", Repeat.EveryDays(3))
    private val mondays = Schedule(listOf(540), "2026-01-01T00:00", Repeat.Weekdays(setOf(1)))
    private val logged0900 =
        data.copy(log = listOf(DoseLog("m", "2026-01-02T09:00", DoseStatus.TAKEN)))
    private val leapYearly = Event("e", "Leap", "2024-02-29", yearly = true)
    private fun expiring(date: String) = AppData(medicines = listOf(Medicine("m", "A", expiry = date)))

    @Test fun noDoseBeforeItWasSet() = assertEquals(
        listOf(at("2026-01-01T21:00")),
        doses(data, day("2026-01-01"), day("2026-01-01")).map { it.due },
    )

    @Test fun endDateIsInclusive() {
        val s = twice.copy(end = "2026-01-03")
        assertTrue(occursOn(s, day("2026-01-03")))
        assertFalse(occursOn(s, day("2026-01-04")))
    }

    @Test fun nextAlarmIsNextDose() =
        assertEquals(at("2026-01-02T09:00"), nextAlarm(data, at("2026-01-01T21:00")))

    @Test fun nothingScheduledMeansNoAlarm() = assertNull(nextAlarm(AppData(), at("2026-01-01T21:00")))

    @Test fun everyThirdDay() = assertEquals(
        listOf(true, false, false, true),
        (1..4).map { occursOn(every3, day("2026-01-0$it")) },
    )

    @Test fun weekdaysOnly() {
        assertTrue(occursOn(mondays, day("2026-01-05")))
        assertFalse(occursOn(mondays, day("2026-01-06")))
    }

    @Test fun catchUpIsAtMost12Hours() =
        assertEquals(at("2026-01-04T10:00"), catchUpStart(at("2026-01-01T00:00"), at("2026-01-04T22:00")))

    @Test fun clockMovedBack() {
        val now = at("2026-01-04T22:00")
        assertEquals(now, catchUpStart(now.plusDays(1), now))
    }

    @Test fun loggedDoseIsNotDueAgain() =
        assertTrue(dueBetween(logged0900, at("2026-01-02T08:00"), at("2026-01-02T10:00")).isEmpty())

    @Test fun snoozedDoseIsDueAtTheNewTimeOnly() {
        val s = data.copy(snoozes = listOf(Snooze("m", "2026-01-02T09:00", "2026-01-02T09:10")))
        val due = dueBetween(s, at("2026-01-02T08:00"), at("2026-01-02T10:00")).single() as Due.DoseDue
        assertEquals(at("2026-01-02T09:00"), due.dose.due)
        assertEquals(at("2026-01-02T09:10"), due.at)
    }

    @Test fun expiryNotice30DaysBefore() = assertEquals(
        at("2026-03-01T09:00"),
        dueBetween(expiring("2026-03-31"), at("2026-03-01T00:00"), at("2026-03-01T23:00")).single().at,
    )

    @Test fun eventRemindsDaysBefore() {
        val e = AppData(events = listOf(Event("e", "Trip", "2026-05-10", minute = 600, remindDaysBefore = listOf(0, 7))))
        assertEquals(
            listOf(at("2026-05-03T10:00"), at("2026-05-10T10:00")),
            dueBetween(e, at("2026-05-01T00:00"), at("2026-05-31T00:00")).map { it.at },
        )
    }

    @Test fun leapDayEvent() = assertEquals(day("2027-02-28"), nextOccurrence(leapYearly, day("2027-01-01")))

    @Test fun pastOneOffEventHasNoNextDate() =
        assertNull(nextOccurrence(Event("e", "x", "2026-01-01"), day("2026-01-02")))
}
