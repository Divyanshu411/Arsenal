package app.arsenal.reminders

import app.arsenal.reminders.DoseStatus.SKIPPED
import app.arsenal.reminders.DoseStatus.TAKEN
import app.arsenal.reminders.ExpiryState.EXPIRED
import app.arsenal.reminders.ExpiryState.OK
import app.arsenal.reminders.ExpiryState.SOON
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

private fun at(s: String) = LocalDateTime.parse(s)
private fun day(s: String) = LocalDate.parse(s)

class ActionsTest {
    private val daily = Schedule(listOf(540), since = "2026-01-01T00:00")
    private val data = AppData(medicines = listOf(Medicine("m", "A", schedule = daily)))
    private val stock10 = AppData(medicines = listOf(Medicine("m", "A", stock = 10, schedule = daily)))
    private val dose = Dose("m", at("2026-01-02T09:00"))
    private val now = at("2026-01-02T09:05")
    private fun expiring(date: String) = Medicine("m", "A", expiry = date)
    private val three = AppData(
        medicines = listOf(
            Medicine("1", "none"),
            Medicine("2", "later", expiry = "2027-01-31"),
            Medicine("3", "soon", expiry = "2026-02-28"),
        ),
    )

    private fun stock(d: AppData) = d.medicines.single().stock

    @Test fun takenTwiceCountsOnce() =
        assertEquals(9, stock(record(record(stock10, dose, TAKEN, now), dose, TAKEN, now)))

    @Test fun undoBySkippingRestoresStock() =
        assertEquals(10, stock(record(record(stock10, dose, TAKEN, now), dose, SKIPPED, now)))

    @Test fun undoOnAnEmptyStockAddsNothing() {
        val empty = stock10.copy(medicines = listOf(Medicine("m", "A", stock = 0)))
        assertEquals(0, stock(record(record(empty, dose, TAKEN, now), dose, SKIPPED, now)))
    }

    @Test fun recordingClearsTheSnooze() {
        val d = record(snooze(data, dose, now), dose, TAKEN, now)
        assertTrue(d.snoozes.isEmpty())
    }

    @Test fun snoozeIsTenMinutesFromNow() =
        assertEquals("2026-01-02T09:15", snooze(data, dose, now).snoozes.single().until)

    @Test fun oldLogIsDropped() {
        val old = data.copy(log = listOf(DoseLog("m", "2025-11-01T09:00", TAKEN)))
        assertEquals(listOf("2026-01-02T09:00"), record(old, dose, TAKEN, now).log.map { it.due })
    }

    @Test fun monthMeansLastDay() = assertEquals(day("2028-02-29"), expiryFromMonth(2028, 2))

    @Test fun expiryStates() {
        assertEquals(EXPIRED, expiryState(expiring("2026-01-01"), day("2026-01-02")))
        assertEquals(SOON, expiryState(expiring("2026-02-01"), day("2026-01-02")))
        assertEquals(OK, expiryState(expiring("2026-02-02"), day("2026-01-02")))
    }

    @Test fun lowStockNeedsAStockCount() {
        assertTrue(isLow(Medicine("m", "A", stock = 5)))
        assertTrue(!isLow(Medicine("m", "A")))
    }

    @Test fun cabinetSortsByExpiry() =
        assertEquals(listOf("soon", "later", "none"), cabinet(three, "").map { it.name })

    @Test fun cabinetSearchIgnoresCase() =
        assertEquals(listOf("later"), cabinet(three, "LAT").map { it.name })

    @Test fun streakStopsAtASkippedDay() {
        val log = listOf(
            DoseLog("m", "2026-01-01T09:00", SKIPPED),
            DoseLog("m", "2026-01-02T09:00", TAKEN),
            DoseLog("m", "2026-01-03T09:00", TAKEN),
        )
        assertEquals(2, streak(data.copy(log = log), day("2026-01-04")))
    }

    @Test fun streakSurvivesAScheduleChange() {
        val changed = daily.copy(since = "2026-01-03T12:00")
        val d = AppData(
            medicines = listOf(Medicine("m", "A", schedule = changed)),
            log = listOf(DoseLog("m", "2026-01-02T09:00", TAKEN), DoseLog("m", "2026-01-03T09:00", TAKEN)),
        )
        assertEquals(2, streak(d, day("2026-01-03")))
    }

    @Test fun missedAfterTwoHours() =
        assertEquals(TodayState.MISSED, today(data, at("2026-01-02T11:01")).first().second)

    @Test fun dueAtTwoHoursExactly() =
        assertEquals(TodayState.DUE, today(data, at("2026-01-02T11:00")).first().second)

    @Test fun addedAfterTheTimeIsNotMissed() {
        val late = data.copy(medicines = listOf(Medicine("m", "A", schedule = daily.copy(since = "2026-01-02T14:00"))))
        assertTrue(today(late, at("2026-01-02T15:00")).isEmpty())
    }
}

class ScheduleChangeTest {
    private val old = Schedule(listOf(540), since = "2026-01-01T00:00")
    private val now = LocalDateTime.parse("2026-01-05T14:00")

    @Test fun otherEditsKeepTheStartTime() = assertEquals(
        old.copy(end = "2026-02-01"),
        changedSchedule(old, listOf(540), Repeat.Daily, "2026-02-01", now),
    )

    @Test fun newTimesStartFromNow() = assertEquals(
        "2026-01-05T14:00",
        changedSchedule(old, listOf(600), Repeat.Daily, null, now).since,
    )

    @Test fun newRepeatStartsFromNow() = assertEquals(
        "2026-01-05T14:00",
        changedSchedule(old, listOf(540), Repeat.EveryDays(2), null, now).since,
    )

    @Test fun timesAreSortedWithoutRepeats() = assertEquals(
        listOf(540, 1260),
        changedSchedule(null, listOf(1260, 540, 1260), Repeat.Daily, null, now).times,
    )
}

class UpcomingEventsTest {
    private val today = LocalDate.parse("2026-05-10")

    @Test fun nearestFirstAndPassedLast() {
        val data = AppData(
            events = listOf(
                Event("1", "old", "2026-01-01"),
                Event("2", "birthday", "2000-05-20", yearly = true),
                Event("3", "now", "2026-05-10"),
            ),
        )
        assertEquals(
            listOf("now" to 0L, "birthday" to 10L, "old" to null),
            upcoming(data, today).map { it.first.title to it.second },
        )
    }
}
