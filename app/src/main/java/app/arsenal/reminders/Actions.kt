package app.arsenal.reminders

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.abs

const val HISTORY_DAYS = 30L
/** How long what was taken is remembered, for the calendar. */
private const val LOG_DAYS = 731L
private const val MISSED_AFTER_HOURS = 2L
private const val SOON_DAYS = 30L

private fun DoseLog.isFor(dose: Dose) = medicineId == dose.medicineId && due == dose.due.toString()
private fun Snooze.isFor(dose: Dose) = medicineId == dose.medicineId && due == dose.due.toString()
private fun Nag.isFor(dose: Dose) = medicineId == dose.medicineId && due == dose.due.toString()

/** Marks a dose. Doing it twice changes nothing; changing Taken to Skipped gives the stock back. */
fun record(data: AppData, dose: Dose, status: DoseStatus, now: LocalDateTime): AppData {
    val snoozes = data.snoozes.filterNot { it.isFor(dose) }
    val old = data.log.firstOrNull { it.isFor(dose) }
    val nags = data.nags.filterNot { it.isFor(dose) }
    if (old?.status == status) return data.copy(snoozes = snoozes, nags = nags)

    val medicine = data.medicines.firstOrNull { it.id == dose.medicineId }
    val stock = medicine?.stock
    val used = if (status == DoseStatus.TAKEN && stock != null) minOf(stock, medicine.perDose) else 0
    val change = (old?.used ?: 0) - used
    val medicines = data.medicines.map {
        if (it.id == dose.medicineId && it.stock != null) it.copy(stock = it.stock + change) else it
    }

    val keepFrom = now.toLocalDate().minusDays(LOG_DAYS)
    val log = (data.log.filterNot { it.isFor(dose) } + DoseLog(dose.medicineId, dose.due.toString(), status, used))
        .filter { LocalDateTime.parse(it.due).toLocalDate() >= keepFrom }

    return data.copy(medicines = medicines, log = log, snoozes = snoozes, nags = nags)
}

fun snooze(data: AppData, dose: Dose, now: LocalDateTime, minutes: Long = 15): AppData {
    if (data.log.any { it.isFor(dose) }) return data
    val until = now.plusMinutes(minutes).truncatedTo(ChronoUnit.MINUTES)
    val others = data.snoozes.filterNot {
        it.isFor(dose) || LocalDateTime.parse(it.until) < now.minusDays(1)
    }
    return data.copy(
        snoozes = others + Snooze(dose.medicineId, dose.due.toString(), until.toString()),
        nags = data.nags.filterNot { it.isFor(dose) },
    )
}

/** Stops the reminder; the medicine stays in storage and what was taken stays in the calendar. */
fun removeReminder(data: AppData, id: String): AppData = data.copy(
    medicines = data.medicines.map { if (it.id == id) it.copy(schedule = null) else it },
    snoozes = data.snoozes.filterNot { it.medicineId == id },
)

/** Marks a medicine as used up. */
fun finish(data: AppData, id: String): AppData = data.copy(
    medicines = data.medicines.map { if (it.id == id) it.copy(finished = true) else it },
    snoozes = data.snoozes.filterNot { it.medicineId == id },
)

/** Brings a finished medicine back. Its reminders count from [now], so the gap is not "missed". */
fun restore(data: AppData, id: String, now: LocalDateTime): AppData = data.copy(
    medicines = data.medicines.map { m ->
        if (m.id != id) return@map m
        val schedule = m.schedule?.let {
            // The every-N-days cycle keeps counting from where it did.
            it.copy(since = now.toString(), anchor = it.anchor ?: it.since.take(10))
        }
        m.copy(finished = false, schedule = schedule)
    },
)

/** A month and year as printed on the pack means the last day of that month. */
fun expiryFromMonth(year: Int, month: Int): LocalDate = YearMonth.of(year, month).atEndOfMonth()

enum class ExpiryState { NONE, OK, SOON, EXPIRED }

fun expiryState(m: Medicine, today: LocalDate): ExpiryState {
    val date = m.expiry?.let(LocalDate::parse) ?: return ExpiryState.NONE
    val left = ChronoUnit.DAYS.between(today, date)
    return when {
        left < 0 -> ExpiryState.EXPIRED
        left <= SOON_DAYS -> ExpiryState.SOON
        else -> ExpiryState.OK
    }
}

fun isLow(m: Medicine): Boolean = m.stock != null && m.stock <= m.lowStockAt

/** Scheduled doses of a day, plus logged ones that a later schedule change no longer produces. */
private fun dosesOn(data: AppData, date: LocalDate): List<Dose> {
    val day = date.toString()
    val logged = data.log.filter { it.due.startsWith(day) }
        .map { Dose(it.medicineId, LocalDateTime.parse(it.due)) }
    return (doses(data, date, date) + logged).distinct().sortedBy { it.due }
}

/** Days in a row, ending yesterday or today, with every dose taken. Days without doses do not break it. */
fun streak(data: AppData, today: LocalDate): Int {
    val taken = data.log.filter { it.status == DoseStatus.TAKEN }
        .map { Dose(it.medicineId, LocalDateTime.parse(it.due)) }
        .toSet()
    var count = 0
    for (back in 0L..HISTORY_DAYS) {
        val due = dosesOn(data, today.minusDays(back))
        if (due.isEmpty()) continue
        if (due.all { it in taken }) count++
        else if (back > 0) break // today may simply not be finished yet
    }
    return minOf(count, HISTORY_DAYS.toInt())
}

/** Search by name or purpose, earliest expiry first, no expiry last. */
fun cabinet(data: AppData, query: String): List<Medicine> =
    data.medicines
        .filter { m -> listOf(m.name, m.purpose).any { it.contains(query.trim(), ignoreCase = true) } }
        .sortedWith(compareBy<Medicine, String?>(nullsLast<String>()) { it.expiry }.thenBy { it.name.lowercase() })

enum class TodayState { UPCOMING, DUE, MISSED, TAKEN, SKIPPED }

private const val CARRY_OVER_HOURS = 12L

/** Today's doses, after those of last night that can still be marked. */
fun today(data: AppData, now: LocalDateTime): List<Pair<Dose, TodayState>> {
    val lastNight = dosesOn(data, now.toLocalDate().minusDays(1))
        .filter { it.due >= now.minusHours(CARRY_OVER_HOURS) }
    return (lastNight + dosesOn(data, now.toLocalDate())).map { it to stateOf(data, it, now) }
}

private fun stateOf(data: AppData, dose: Dose, now: LocalDateTime): TodayState {
    val log = data.log.firstOrNull { it.isFor(dose) }
    val snoozedTo = data.snoozes.firstOrNull { it.isFor(dose) }?.let { LocalDateTime.parse(it.until) }
    // A snoozed dose counts from when it rings again.
    val ringsAt = snoozedTo ?: dose.due
    return when {
        log?.status == DoseStatus.TAKEN -> TodayState.TAKEN
        log?.status == DoseStatus.SKIPPED -> TodayState.SKIPPED
        now < ringsAt -> TodayState.UPCOMING
        now > ringsAt.plusHours(MISSED_AFTER_HOURS) -> TodayState.MISSED
        else -> TodayState.DUE
    }
}

/** Every dose of one day, past or to come, with how it stands at [now]. */
fun dayDoses(data: AppData, date: LocalDate, now: LocalDateTime): List<Pair<Dose, TodayState>> =
    dosesOn(data, date).map { it to stateOf(data, it, now) }

/** What the calendar says about a whole day. */
enum class DayMark { NONE, TAKEN, MISSED, SCHEDULED, SKIPPED }

fun dayMark(states: List<TodayState>): DayMark = when {
    states.isEmpty() -> DayMark.NONE
    TodayState.MISSED in states -> DayMark.MISSED
    TodayState.DUE in states || TodayState.UPCOMING in states -> DayMark.SCHEDULED
    TodayState.SKIPPED in states -> DayMark.SKIPPED
    else -> DayMark.TAKEN
}

/** The dose to show on the home tile: due now, else missed, else the next one. */
fun nextDose(doses: List<Pair<Dose, TodayState>>): Pair<Dose, TodayState>? =
    listOf(TodayState.DUE, TodayState.MISSED, TodayState.UPCOMING)
        .firstNotNullOfOrNull { state -> doses.firstOrNull { it.second == state } }

/** Takes a mark back, returns the stock it used and, unless a newer dose is due, rings again. */
fun unmark(data: AppData, dose: Dose, now: LocalDateTime = LocalDateTime.now()): AppData {
    val old = data.log.firstOrNull { it.isFor(dose) } ?: return data
    val medicines = data.medicines.map {
        if (it.id == dose.medicineId && it.stock != null) it.copy(stock = it.stock + old.used) else it
    }
    val undone = data.copy(medicines = medicines, log = data.log.filterNot { it.isFor(dose) })
    val replaced = doses(data, dose.due.toLocalDate(), now.toLocalDate())
        .any { it.medicineId == dose.medicineId && it.due > dose.due && it.due <= now }
    return if (dose.due > now || replaced) undone else rang(undone, listOf(Due.DoseDue(dose, dose.due)), now)
}

/** An editor left open must not put back a stock that a dose has lowered meanwhile. */
fun savedStock(typed: Int?, shownAtOpen: Int?, current: Int?): Int? =
    if (typed == shownAtOpen) current else typed

/**
 * The schedule after an edit. A new repeat or [first] day restarts it from [now]. New times
 * alone keep the every-N-days cycle, and today's doses at the times that stay.
 */
fun changedSchedule(
    old: Schedule?,
    times: List<Int>,
    repeat: Repeat,
    end: String?,
    now: LocalDateTime,
    first: LocalDate? = null,
): Schedule {
    val sorted = times.distinct().sorted()
    val oldAnchor = old?.let { it.anchor ?: LocalDateTime.parse(it.since).toLocalDate().toString() }
    val sameCycle = old != null && old.repeat == repeat && (first == null || first.toString() == oldAnchor)
    val since = when {
        !sameCycle -> now.toString()
        old!!.times.distinct().sorted() == sorted -> old.since
        else -> {
            val today = now.toLocalDate()
            sorted.filter { it in old.times && occursOn(old, today) }
                .map { minuteOfDay(today, it) }
                .firstOrNull { it <= now && it >= LocalDateTime.parse(old.since) }
                ?.toString() ?: now.toString()
        }
    }
    val anchor = when {
        repeat !is Repeat.EveryDays -> null
        sameCycle -> old!!.anchor ?: oldAnchor.takeIf { since != old.since }
        else -> (first ?: now.toLocalDate()).toString()
    }
    return Schedule(sorted, since, repeat, end, anchor)
}

/**
 * Events with the days until each, or below zero for the days since a one-off has passed. What is
 * still to come goes first, nearest first; then the passed, latest first.
 */
fun upcoming(data: AppData, today: LocalDate): List<Pair<Event, Long>> =
    data.events
        .map { e -> e to ChronoUnit.DAYS.between(today, nextOccurrence(e, today) ?: LocalDate.parse(e.date)) }
        .sortedWith(compareBy<Pair<Event, Long>> { it.second < 0 }.thenBy { abs(it.second) })

/** How a notice for something on [on] reads on [today], which may be later than planned. */
fun eventNoticeText(on: LocalDate, today: LocalDate): String {
    val left = ChronoUnit.DAYS.between(today, on)
    return when {
        left < 0 -> "Was on " + on.format(DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH))
        left == 0L -> "Today"
        left == 1L -> "Tomorrow"
        else -> "In $left days"
    }
}
