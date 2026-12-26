package app.arsenal.widget

import app.arsenal.reminders.AppData
import app.arsenal.reminders.Dose
import app.arsenal.reminders.DoseLog
import app.arsenal.reminders.DoseStatus.TAKEN
import app.arsenal.reminders.Medicine
import app.arsenal.reminders.Schedule
import app.arsenal.reminders.Snooze
import app.arsenal.reminders.TodayState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDateTime

private fun at(s: String) = LocalDateTime.parse(s)

class WidgetModelTest {
    private val data = AppData(
        medicines = listOf(Medicine("m", "A", schedule = Schedule(listOf(540, 1260), since = "2026-01-01T00:00"))),
    )

    @Test fun showsTheNextDoseAndCountsTheTaken() {
        val logged = data.copy(log = listOf(DoseLog("m", "2026-01-02T09:00", TAKEN)))
        val card = medicineCard(logged, at("2026-01-02T12:00"))
        assertEquals(Dose("m", at("2026-01-02T21:00")), card.dose)
        assertEquals(TodayState.UPCOMING, card.state)
        assertEquals(1 to 2, card.taken to card.total)
    }

    @Test fun aSnoozedDoseShowsWhenItRingsAgain() {
        val snoozed = data.copy(snoozes = listOf(Snooze("m", "2026-01-02T09:00", "2026-01-02T09:15")))
        assertEquals(at("2026-01-02T09:15"), medicineCard(snoozed, at("2026-01-02T09:05")).ringsAt)
    }

    @Test fun nothingLeftToTake() {
        val logged = data.copy(
            log = listOf(DoseLog("m", "2026-01-02T09:00", TAKEN), DoseLog("m", "2026-01-02T21:00", TAKEN)),
        )
        val card = medicineCard(logged, at("2026-01-02T22:00"))
        assertNull(card.dose)
        assertEquals(2 to 2, card.taken to card.total)
    }

    @Test fun redrawsWhenADueDoseBecomesMissed() =
        assertEquals(at("2026-01-02T11:01"), nextRefresh(data, at("2026-01-02T09:05")))

    @Test fun redrawsAtMidnightWhenNothingIsSooner() =
        assertEquals(at("2026-01-03T00:00"), nextRefresh(AppData(), at("2026-01-02T09:05")))
}
