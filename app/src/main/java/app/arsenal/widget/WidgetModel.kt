package app.arsenal.widget

import app.arsenal.reminders.AppData
import app.arsenal.reminders.Dose
import app.arsenal.reminders.TodayState
import app.arsenal.reminders.nextDose
import app.arsenal.reminders.today
import java.time.LocalDateTime

/** What the medicine widget shows: the dose that matters now and how far the day has got. */
data class MedicineCard(
    val dose: Dose?,
    val state: TodayState?,
    val ringsAt: LocalDateTime?,
    val taken: Int,
    val total: Int,
)

private fun ringsAt(data: AppData, dose: Dose): LocalDateTime =
    data.snoozes.firstOrNull { it.medicineId == dose.medicineId && it.due == dose.due.toString() }
        ?.let { LocalDateTime.parse(it.until) } ?: dose.due

fun medicineCard(data: AppData, now: LocalDateTime): MedicineCard {
    val doses = today(data, now)
    val next = nextDose(doses)
    return MedicineCard(
        next?.first,
        next?.second,
        next?.let { ringsAt(data, it.first) },
        doses.count { it.second == TodayState.TAKEN },
        doses.size,
    )
}

/** When a widget next reads differently without anything being changed. */
fun nextRefresh(data: AppData, now: LocalDateTime): LocalDateTime {
    val changes = today(data, now).mapNotNull { (dose, state) ->
        when (state) {
            TodayState.UPCOMING -> ringsAt(data, dose)
            // A minute past the two hours after which it counts as missed.
            TodayState.DUE -> ringsAt(data, dose).plusHours(2).plusMinutes(1)
            else -> null
        }
    }
    return (changes + now.toLocalDate().plusDays(1).atStartOfDay()).filter { it > now }.min()
}
