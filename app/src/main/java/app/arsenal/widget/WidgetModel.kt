package app.arsenal.widget

import app.arsenal.reminders.AppData
import app.arsenal.reminders.Dose
import app.arsenal.reminders.Event
import app.arsenal.reminders.TodayState
import app.arsenal.reminders.today
import app.arsenal.reminders.upcoming
import java.time.LocalDate
import java.time.LocalDateTime

/** A dose on the medicine widget; [ringsAt] is later than it was due when snoozed. */
data class ToTake(val dose: Dose, val state: TodayState, val ringsAt: LocalDateTime)

/** Today's doses that are still to take or taken, earliest first, and how far the day has got. */
data class MedicineList(val rows: List<ToTake>, val taken: Int, val total: Int)

private fun ringsAt(data: AppData, dose: Dose): LocalDateTime =
    data.snoozes.firstOrNull { it.medicineId == dose.medicineId && it.due == dose.due.toString() }
        ?.let { LocalDateTime.parse(it.until) } ?: dose.due

fun medicineList(data: AppData, now: LocalDateTime): MedicineList {
    val doses = today(data, now)
    val open = setOf(TodayState.DUE, TodayState.MISSED, TodayState.UPCOMING)
    // Last night's doses are listed only while they can still be taken.
    val listed = doses.filter { (dose, state) ->
        state in open || state == TodayState.TAKEN && dose.due.toLocalDate() == now.toLocalDate()
    }
    return MedicineList(
        listed.map { (dose, state) -> ToTake(dose, state, ringsAt(data, dose)) },
        doses.count { it.second == TodayState.TAKEN },
        doses.size,
    )
}

/** The event the countdown widget shows: the [chosen] one, else the nearest. */
fun highlighted(data: AppData, today: LocalDate, chosen: String?): Pair<Event, Long>? {
    val all = upcoming(data, today)
    return all.firstOrNull { it.first.id == chosen } ?: all.firstOrNull()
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
