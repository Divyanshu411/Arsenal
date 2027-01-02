package app.arsenal.reminders

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import app.arsenal.widget.updateWidgets
import app.arsenal.store
import java.time.LocalDateTime
import java.time.ZoneId

/** Keeps exactly one alarm, for the next thing due. */
fun reschedule(context: Context, now: LocalDateTime = LocalDateTime.now()) {
    val alarms = context.getSystemService(AlarmManager::class.java)
    val alarm = PendingIntent.getBroadcast(
        context, 0, Intent(context, AlarmReceiver::class.java),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
    alarms.cancel(alarm)
    // Every change to the data comes through here. A widget that fails must not stop reminders.
    runCatching { updateWidgets(context) }.onFailure { Log.w("Arsenal", "Widgets not updated", it) }
    val next = nextAlarm(context.store.data.value, now) ?: return
    val millis = next.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarms.canScheduleExactAlarms()) {
        alarms.setAlarmClock(AlarmManager.AlarmClockInfo(millis, openApp(context)), alarm)
    } else {
        alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, alarm)
    }
}

/** Announces everything that became due since the last time, then sets the next alarm. */
fun fire(context: Context) {
    val now = LocalDateTime.now()
    announceDue(context, now)
    if (!context.store.damaged) reschedule(context, now)
}

private fun announceDue(context: Context, now: LocalDateTime) {
    val store = context.store
    // Nothing is known about what is due, so say so rather than go quiet.
    if (store.damaged) return announceDamaged(context)
    val data = store.data.value
    val due = catchUp(data, data.lastFired?.let(LocalDateTime::parse), now)
    // A newer dose takes the place of an older one's notification.
    liveNags(data)
        .filter { nag -> due.any { it is Due.DoseDue && it.dose.medicineId == nag.medicineId } }
        .forEach { cancelDoseNotification(context, Dose(it.medicineId, LocalDateTime.parse(it.due))) }
    due.forEach { announce(context, data, it) }
    if (!store.update { rang(it, due, now).copy(lastFired = now.toString()) }) announceUnsaved(context)
}

/**
 * Every user change goes through here. Announcing first moves lastFired to now, so something added
 * with a time already past is not announced as if it had been missed. False when not saved.
 */
fun edit(context: Context, change: (AppData) -> AppData): Boolean {
    announceDue(context, LocalDateTime.now())
    val store = context.store
    fun inUse() = store.data.value.medicines.filterNot { it.finished }.map { it.id }.toSet()
    fun reminded() = store.data.value.medicines.filter { it.schedule != null }.map { it.id }.toSet()
    val before = inUse()
    val remindedBefore = reminded()
    val saved = store.update(change)
    if (!saved && !store.damaged) announceUnsaved(context)
    ((before - inUse()) + (remindedBefore - reminded())).forEach { cancelMedicineNotifications(context, it) }
    reschedule(context)
    return saved
}

/** Taken or Skip, from a notification or from a screen. */
fun markDose(context: Context, dose: Dose, status: DoseStatus) {
    fun medicine() = context.store.data.value.medicines.firstOrNull { it.id == dose.medicineId }
    val wasLow = medicine()?.let(::isLow) ?: false
    // Unsaved: the reminder stays up.
    if (!edit(context) { record(it, dose, status, LocalDateTime.now()) }) return
    cancelDoseNotification(context, dose)
    val after = medicine()
    if (status == DoseStatus.TAKEN && !wasLow && after != null && isLow(after)) announceLowStock(context, after)
}

fun snoozeDose(context: Context, dose: Dose) {
    if (edit(context) { snooze(it, dose, LocalDateTime.now()) }) cancelDoseNotification(context, dose)
}
