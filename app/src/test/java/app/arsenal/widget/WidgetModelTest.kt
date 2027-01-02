package app.arsenal.widget

import app.arsenal.reminders.AppData
import app.arsenal.reminders.Dose
import app.arsenal.reminders.DoseLog
import app.arsenal.reminders.DoseStatus.SKIPPED
import app.arsenal.reminders.DoseStatus.TAKEN
import app.arsenal.reminders.Event
import app.arsenal.reminders.Medicine
import app.arsenal.reminders.Schedule
import app.arsenal.reminders.Snooze
import app.arsenal.reminders.TodayState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

private fun at(s: String) = LocalDateTime.parse(s)

class WidgetModelTest {
    private val data = AppData(
        medicines = listOf(
            Medicine("m", "A", schedule = Schedule(listOf(540, 1260), since = "2026-01-02T00:00")),
            Medicine("n", "B", schedule = Schedule(listOf(720), since = "2026-01-02T00:00")),
        ),
    )

    @Test fun listsEveryDoseStillToTakeInTimeOrder() {
        val list = medicineList(data, at("2026-01-02T12:00"))
        assertEquals(
            listOf(
                Dose("m", at("2026-01-02T09:00")) to TodayState.MISSED,
                Dose("n", at("2026-01-02T12:00")) to TodayState.DUE,
                Dose("m", at("2026-01-02T21:00")) to TodayState.UPCOMING,
            ),
            list.rows.map { it.dose to it.state },
        )
        assertEquals(0 to 3, list.taken to list.total)
    }

    @Test fun takenDosesStayInPlaceAndSkippedOnesLeave() {
        val logged = data.copy(
            log = listOf(DoseLog("m", "2026-01-02T09:00", TAKEN), DoseLog("n", "2026-01-02T12:00", SKIPPED)),
        )
        val list = medicineList(logged, at("2026-01-02T13:00"))
        assertEquals(
            listOf(
                Dose("m", at("2026-01-02T09:00")) to TodayState.TAKEN,
                Dose("m", at("2026-01-02T21:00")) to TodayState.UPCOMING,
            ),
            list.rows.map { it.dose to it.state },
        )
        assertEquals(1 to 3, list.taken to list.total)
    }

    @Test fun aDoseTakenLastNightIsNotListedToday() {
        val logged = data.copy(log = listOf(DoseLog("m", "2026-01-02T21:00", TAKEN)))
        val list = medicineList(logged, at("2026-01-03T07:00"))
        assertEquals(
            listOf(at("2026-01-03T09:00"), at("2026-01-03T12:00"), at("2026-01-03T21:00")),
            list.rows.map { it.dose.due },
        )
    }

    @Test fun aSnoozedDoseShowsWhenItRingsAgain() {
        val snoozed = data.copy(snoozes = listOf(Snooze("m", "2026-01-02T09:00", "2026-01-02T09:15")))
        assertEquals(at("2026-01-02T09:15"), medicineList(snoozed, at("2026-01-02T09:05")).rows.first().ringsAt)
    }

    private val events = AppData(
        events = listOf(Event("a", "Soon", "2026-01-05"), Event("b", "Later", "2026-03-01")),
    )
    private val today = LocalDate.parse("2026-01-02")

    @Test fun highlightsTheChosenEvent() =
        assertEquals("b", highlighted(events, today, "b")?.first?.id)

    @Test fun highlightsTheNearestWhenNoneIsChosenOrTheChosenOneIsGone() {
        assertEquals("a", highlighted(events, today, null)?.first?.id)
        assertEquals("a", highlighted(events, today, "deleted")?.first?.id)
        assertNull(highlighted(AppData(), today, "a"))
    }

    @Test fun redrawsWhenADueDoseBecomesMissed() =
        assertEquals(at("2026-01-02T11:01"), nextRefresh(data, at("2026-01-02T09:05")))

    @Test fun redrawsAtMidnightWhenNothingIsSooner() =
        assertEquals(at("2026-01-03T00:00"), nextRefresh(AppData(), at("2026-01-02T09:05")))
}
