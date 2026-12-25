package app.arsenal.reminders

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.time.LocalDateTime

private fun at(s: String) = LocalDateTime.parse(s)

class FixesTest {
    @get:Rule val tmp = TemporaryFolder()

    private val daily = Schedule(listOf(540), since = "2026-01-01T00:00")
    private val data = AppData(medicines = listOf(Medicine("m", "A", schedule = daily)))

    @Test fun farOffEventStillWakesTheApp() {
        val far = AppData(events = listOf(Event("e", "x", "2029-06-01")))
        assertEquals(at("2027-02-05T09:00"), nextAlarm(far, at("2026-01-01T09:00")))
    }

    @Test fun aFailedSaveDoesNotThrowOrChangeAnything() {
        val f = File(tmp.root, "a.json")
        val store = Store(f)
        // A directory where the temporary file goes makes every write fail.
        File(f.path + ".tmp").mkdir()
        assertFalse(store.update { data })
        assertTrue(store.data.value.medicines.isEmpty())
    }

    @Test fun aSaveReportsSuccess() = assertTrue(Store(File(tmp.root, "b.json")).update { data })

    @Test fun aLateSnoozeRingsAsDue() {
        val snoozed = data.copy(snoozes = listOf(Snooze("m", "2026-01-02T09:00", "2026-01-02T11:30")))
        assertEquals(TodayState.DUE, today(snoozed, at("2026-01-02T11:30")).single { it.first.due == at("2026-01-02T09:00") }.second)
    }

    @Test fun historyListsMissedDoses() {
        val marked = data.copy(log = listOf(DoseLog("m", "2026-01-02T09:00", DoseStatus.TAKEN)))
        assertEquals(
            listOf("2026-01-03T09:00" to TodayState.MISSED, "2026-01-02T09:00" to TodayState.TAKEN, "2026-01-01T09:00" to TodayState.MISSED),
            history(marked, at("2026-01-03T12:00")).map { it.first.due.toString() to it.second },
        )
    }

    @Test fun historyLeavesOutDosesStillOpen() = assertTrue(history(data, at("2026-01-01T10:00")).isEmpty())

    @Test fun passedOneOffEventStillLeavesAnAlarm() =
        assertNotNull(nextAlarm(AppData(events = listOf(Event("e", "x", "2025-01-01"))), at("2026-01-01T09:00")))
}
