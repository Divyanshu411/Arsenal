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

    @Test fun snoozeIsFifteenMinutesFromNow() =
        assertEquals("2026-01-02T09:20", snooze(data, dose, now).snoozes.single().until)

    @Test fun oldLogIsDropped() {
        val old = data.copy(log = listOf(DoseLog("m", "2023-11-01T09:00", TAKEN)))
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

    @Test fun nearestFirstThenPassedCountingUp() {
        val data = AppData(
            events = listOf(
                Event("1", "older", "2026-01-01"),
                Event("2", "birthday", "2000-05-20", yearly = true),
                Event("3", "now", "2026-05-10"),
                Event("4", "yesterday", "2026-05-09"),
            ),
        )
        assertEquals(
            listOf("now" to 0L, "birthday" to 10L, "yesterday" to -1L, "older" to -129L),
            upcoming(data, today).map { it.first.title to it.second },
        )
    }
}

class ReviewFixTest {
    private val nightly = Schedule(listOf(1380), since = "2026-01-01T00:00")
    private val data = AppData(medicines = listOf(Medicine("m", "A", stock = 10, schedule = nightly)))
    private val dose = Dose("m", at("2026-01-02T23:00"))

    @Test fun lateEveningDoseIsStillThereAfterMidnight() = assertEquals(
        listOf(dose to TodayState.DUE, Dose("m", at("2026-01-03T23:00")) to TodayState.UPCOMING),
        today(data, at("2026-01-03T00:10")),
    )

    @Test fun yesterdayLeavesAfterTwelveHours() = assertEquals(
        listOf("2026-01-03T23:00"),
        today(data, at("2026-01-03T11:01")).map { it.first.due.toString() },
    )

    @Test fun undoRemovesTheMarkAndReturnsTheStock() {
        val taken = record(data, dose, TAKEN, at("2026-01-02T23:05"))
        val undone = unmark(taken, dose)
        assertTrue(undone.log.isEmpty())
        assertEquals(10, undone.medicines.single().stock)
    }

    @Test fun theDoseDueNowComesBeforeAnOldMissedOne() {
        val morning = Dose("m", at("2026-01-02T09:00"))
        val evening = Dose("m", at("2026-01-02T21:00"))
        assertEquals(
            evening to TodayState.DUE,
            nextDose(listOf(morning to TodayState.MISSED, evening to TodayState.DUE)),
        )
    }

    @Test fun savingAnUntouchedStockKeepsTheCurrentOne() {
        assertEquals(9, savedStock(typed = 10, shownAtOpen = 10, current = 9))
        assertEquals(30, savedStock(typed = 30, shownAtOpen = 10, current = 9))
    }

    private val weekly = Schedule(listOf(540), since = "2026-01-05T08:00", repeat = Repeat.EveryDays(7))

    @Test fun movingTheTimeKeepsTheWeekday() {
        val s = changedSchedule(weekly, listOf(1200), Repeat.EveryDays(7), null, at("2026-01-07T10:00"))
        assertTrue(!occursOn(s, day("2026-01-07")))
        assertTrue(occursOn(s, day("2026-01-12")))
    }

    @Test fun firstDayCanBeChosen() {
        val s = changedSchedule(null, listOf(540), Repeat.EveryDays(7), null, at("2026-01-07T10:00"), day("2026-01-09"))
        assertTrue(!occursOn(s, day("2026-01-07")))
        assertTrue(occursOn(s, day("2026-01-16")))
    }

    @Test fun changingTheEveningTimeKeepsTheOpenMorningDose() {
        val old = Schedule(listOf(540, 1020), since = "2026-01-01T00:00")
        val s = changedSchedule(old, listOf(540, 1080), Repeat.Daily, null, at("2026-01-02T09:30"))
        assertEquals("2026-01-02T09:00", s.since)
    }

    @Test fun doseLineNamesTheForm() {
        assertEquals("1 tablet", doseLine(Medicine("m", "A")))
        assertEquals("2 pills · 500 mg", doseLine(Medicine("m", "A", dose = "500 mg", perDose = 2, form = MedicineForm.PILL)))
        assertEquals("10 ml", doseLine(Medicine("m", "A", perDose = 10, form = MedicineForm.LIQUID)))
    }

    @Test fun formAndIconSurviveSaving() {
        val saved = AppData(
            medicines = listOf(Medicine("m", "A", form = MedicineForm.LIQUID)),
            events = listOf(Event("e", "T", "2026-01-01", icon = "cake")),
        )
        assertEquals(saved, decode(encode(saved)))
    }

    @Test fun eventNoticeIsWordedForTheDayItAppears() {
        val on = day("2026-05-10")
        assertEquals("Tomorrow", eventNoticeText(on, day("2026-05-09")))
        assertEquals("Today", eventNoticeText(on, on))
        assertEquals("In 7 days", eventNoticeText(on, day("2026-05-03")))
        assertEquals("Was on 10 May", eventNoticeText(on, day("2026-05-11")))
    }

    @Test fun phoneOffAllDayStillAnnouncesEventsButNotOldDoses() {
        val d = AppData(
            medicines = listOf(Medicine("m", "A", schedule = Schedule(listOf(480), "2026-01-01T00:00"))),
            events = listOf(Event("e", "Birthday", "2026-01-02")),
        )
        val due = catchUp(d, at("2026-01-02T07:00"), at("2026-01-02T22:00"))
        assertEquals(listOf("e"), due.map { (it as Due.EventDue).eventId })
    }
}
