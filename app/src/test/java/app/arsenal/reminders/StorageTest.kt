package app.arsenal.reminders

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

private fun at(s: String) = LocalDateTime.parse(s)

class StorageTest {
    private val daily = Schedule(listOf(540), since = "2026-01-01T00:00")
    private val medicine = Medicine("m", "A", expiry = "2026-03-31", schedule = daily)
    private val data = AppData(
        medicines = listOf(medicine),
        snoozes = listOf(Snooze("m", "2026-01-02T09:00", "2026-01-02T09:10")),
    )

    @Test fun aFinishedMedicineRingsForNothing() {
        val finished = finish(data, "m")
        assertNull(nextAlarm(finished, at("2026-01-02T09:05")))
        assertTrue(today(finished, at("2026-01-02T09:05")).isEmpty())
    }

    @Test fun whatWasTakenStaysInHistory() {
        val dose = Dose("m", at("2026-01-01T09:00"))
        val finished = finish(record(data, dose, DoseStatus.TAKEN, at("2026-01-01T09:01")), "m")
        assertEquals(listOf(dose), dayDoses(finished, LocalDate.parse("2026-01-01"), at("2026-01-03T12:00")).map { it.first })
    }

    @Test fun restoringStartsFromNowSoNothingCountsAsMissed() {
        val back = restore(finish(data, "m"), "m", at("2026-02-01T12:00"))
        assertTrue(dayDoses(back, LocalDate.parse("2026-01-20"), at("2026-02-01T12:00")).isEmpty())
        assertEquals(at("2026-02-02T09:00"), nextAlarm(back, at("2026-02-01T12:00")))
    }

    @Test fun restoringKeepsAnEveryOtherDayCycle() {
        val other = medicine.copy(expiry = null, schedule = daily.copy(repeat = Repeat.EveryDays(2)))
        val back = restore(finish(AppData(medicines = listOf(other)), "m"), "m", at("2026-01-04T12:00"))
        assertEquals(at("2026-01-05T09:00"), nextAlarm(back, at("2026-01-04T12:00")))
    }

    @Test fun storageDetailsSurviveASaveAndLoad() {
        val full = AppData(
            medicines = listOf(Medicine("s", "ORS", purpose = "Dehydration", packets = 6, finished = true, form = MedicineForm.SACHET)),
        )
        assertEquals(full, decode(encode(full)))
    }

    @Test fun searchFindsWhatAMedicineIsFor() {
        val stored = AppData(medicines = listOf(Medicine("s", "Dolo", purpose = "Fever")))
        assertEquals(listOf("Dolo"), cabinet(stored, "fev").map { it.name })
    }
}
