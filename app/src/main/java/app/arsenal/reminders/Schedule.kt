package app.arsenal.reminders

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

data class Dose(val medicineId: String, val due: LocalDateTime)

sealed interface Due {
    val at: LocalDateTime

    data class DoseDue(val dose: Dose, override val at: LocalDateTime) : Due
    data class EventDue(val eventId: String, val daysBefore: Int, override val at: LocalDateTime) : Due
    data class ExpiryDue(val medicineId: String, val daysLeft: Int, override val at: LocalDateTime) : Due
}

private val expiryNoticeDays = listOf(30, 7, 0)
private const val EXPIRY_NOTICE_MINUTE = 540
private const val CATCH_UP_HOURS = 12L
private const val NOTICE_CATCH_UP_HOURS = 24L * 7
private const val SOON_DAYS = 2L
private const val LOOK_AHEAD_DAYS = 400L

fun minuteOfDay(date: LocalDate, minute: Int): LocalDateTime = date.atTime(minute / 60, minute % 60)

private fun days(from: LocalDate, to: LocalDate) =
    generateSequence(from) { it.plusDays(1) }.takeWhile { it <= to }

fun occursOn(s: Schedule, date: LocalDate): Boolean {
    val start = LocalDateTime.parse(s.since).toLocalDate()
    if (date < start) return false
    if (s.end != null && date > LocalDate.parse(s.end)) return false
    return when (val r = s.repeat) {
        Repeat.Daily -> true
        is Repeat.Weekdays -> date.dayOfWeek.value in r.days
        is Repeat.EveryDays -> {
            val anchor = s.anchor?.let(LocalDate::parse) ?: start
            date >= anchor && ChronoUnit.DAYS.between(anchor, date) % r.n == 0L
        }
    }
}

/** Scheduled doses on the days [from]..[to], none before the schedule was set. */
fun doses(data: AppData, from: LocalDate, to: LocalDate): List<Dose> =
    data.medicines.flatMap { medicine ->
        val s = medicine.schedule?.takeUnless { medicine.finished } ?: return@flatMap emptyList<Dose>()
        val since = LocalDateTime.parse(s.since)
        days(from, to).filter { occursOn(s, it) }
            .flatMap { date -> s.times.asSequence().map { Dose(medicine.id, minuteOfDay(date, it)) } }
            .filter { it.due >= since }
            .toList()
    }.sortedBy { it.due }

/** The first date on or after [from], or null for a one-off event that has passed. */
fun nextOccurrence(e: Event, from: LocalDate): LocalDate? {
    val date = LocalDate.parse(e.date)
    if (date >= from) return date
    if (!e.yearly) return null
    // withYear turns 29 February into 28 February in other years.
    val thisYear = date.withYear(from.year)
    return if (thisYear >= from) thisYear else date.withYear(from.year + 1)
}

/** Everything to announce after [after], up to and including [upTo]. */
fun dueBetween(data: AppData, after: LocalDateTime, upTo: LocalDateTime): List<Due> {
    if (upTo <= after) return emptyList()
    fun inRange(t: LocalDateTime) = t > after && t <= upTo

    val logged = data.log.map { it.medicineId to it.due }.toSet()
    val snoozed = data.snoozes.map { it.medicineId to it.due }.toSet()
    val inUse = data.medicines.filterNot { it.finished }
    val medicineIds = inUse.map { it.id }.toSet()

    val scheduled = doses(data, after.toLocalDate(), upTo.toLocalDate())
        .filter {
            val key = it.medicineId to it.due.toString()
            inRange(it.due) && key !in logged && key !in snoozed
        }
        .map { Due.DoseDue(it, it.due) }

    val again = data.snoozes
        .filter { it.medicineId in medicineIds && (it.medicineId to it.due) !in logged }
        .map { Due.DoseDue(Dose(it.medicineId, LocalDateTime.parse(it.due)), LocalDateTime.parse(it.until)) }
        .filter { inRange(it.at) }

    val events = data.events.flatMap { e ->
        e.remindDaysBefore.flatMap { before ->
            days(after.toLocalDate(), upTo.toLocalDate())
                .filter { val on = it.plusDays(before.toLong()); nextOccurrence(e, on) == on }
                .map { Due.EventDue(e.id, before, minuteOfDay(it, e.minute)) }
                .filter { inRange(it.at) }
                .toList()
        }
    }

    val expiry = inUse.flatMap { m ->
        val date = m.expiry?.let(LocalDate::parse) ?: return@flatMap emptyList<Due.ExpiryDue>()
        expiryNoticeDays
            .map { Due.ExpiryDue(m.id, it, minuteOfDay(date.minusDays(it.toLong()), EXPIRY_NOTICE_MINUTE)) }
            .filter { inRange(it.at) }
    }

    return (scheduled + again + events + expiry).sortedBy { it.at }
}

/** Where to start looking when the alarm fires: never more than [hours] back, never ahead. */
fun catchUpStart(lastFired: LocalDateTime?, now: LocalDateTime, hours: Long = CATCH_UP_HOURS): LocalDateTime =
    lastFired?.coerceIn(now.minusHours(hours), now) ?: now

/** What to announce now. Old doses are dropped after 12 hours, events and expiry after a week. */
fun catchUp(data: AppData, lastFired: LocalDateTime?, now: LocalDateTime): List<Due> {
    val doses = dueBetween(data, catchUpStart(lastFired, now), now).filterIsInstance<Due.DoseDue>()
    val others = dueBetween(data, catchUpStart(lastFired, now, NOTICE_CATCH_UP_HOURS), now)
        .filterNot { it is Due.DoseDue }
    return (doses + others).sortedBy { it.at }
}

fun nextAlarm(data: AppData, now: LocalDateTime): LocalDateTime? {
    val end = now.plusDays(LOOK_AHEAD_DAYS)
    // The next thing is nearly always close, so the long search is seldom needed.
    (dueBetween(data, now, now.plusDays(SOON_DAYS)).firstOrNull() ?: dueBetween(data, now, end).firstOrNull())
        ?.let { return it.at }
    // Something may lie further off than the search reaches: wake then and look again.
    val more = data.events.isNotEmpty() || data.medicines.any { !it.finished && (it.schedule != null || it.expiry != null) }
    return end.takeIf { more }
}
