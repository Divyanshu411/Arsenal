package app.arsenal.reminders

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

private fun at(s: String) = LocalDateTime.parse(s)
private fun day(s: String) = LocalDate.parse(s)

class CalendarTest {
    private val daily = Schedule(listOf(540), since = "2026-01-01T00:00")
    private val data = AppData(medicines = listOf(Medicine("m", "A", schedule = daily)))
    private val now = at("2026-01-03T08:00")

    private fun states(d: AppData, date: String) = dayDoses(d, day(date), now).map { it.second }

    @Test fun aPastDayShowsWhatWasAndWasNotTaken() {
        val marked = record(data, Dose("m", at("2026-01-01T09:00")), DoseStatus.TAKEN, now)
        assertEquals(listOf(TodayState.TAKEN), states(marked, "2026-01-01"))
        assertEquals(listOf(TodayState.MISSED), states(marked, "2026-01-02"))
    }

    @Test fun aFutureDayShowsWhatIsScheduled() =
        assertEquals(listOf(TodayState.UPCOMING), states(data, "2026-03-15"))

    @Test fun eachDayHasOneMark() {
        fun mark(vararg s: TodayState) = dayMark(s.toList())
        assertEquals(DayMark.NONE, mark())
        assertEquals(DayMark.TAKEN, mark(TodayState.TAKEN, TodayState.TAKEN))
        assertEquals(DayMark.MISSED, mark(TodayState.TAKEN, TodayState.MISSED, TodayState.UPCOMING))
        assertEquals(DayMark.SCHEDULED, mark(TodayState.TAKEN, TodayState.DUE))
        assertEquals(DayMark.SKIPPED, mark(TodayState.TAKEN, TodayState.SKIPPED))
    }

    @Test fun whatWasTakenIsKeptForTwoYears() {
        val old = data.copy(log = listOf(DoseLog("m", "2024-06-01T09:00", DoseStatus.TAKEN)))
        val next = record(old, Dose("m", at("2026-01-02T09:00")), DoseStatus.TAKEN, now)
        assertEquals(2, next.log.size)
    }

    @Test fun removingAReminderKeepsTheMedicineAndWhatWasTaken() {
        val marked = record(data, Dose("m", at("2026-01-01T09:00")), DoseStatus.TAKEN, now)
            .copy(snoozes = listOf(Snooze("m", "2026-01-02T09:00", "2026-01-03T09:00")))
        val removed = removeReminder(marked, "m")
        assertEquals("A", removed.medicines.single().name)
        assertNull(nextAlarm(removed, now))
        assertEquals(listOf(TodayState.TAKEN), states(removed, "2026-01-01"))
    }
}
