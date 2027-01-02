package app.arsenal.reminders

import app.arsenal.design.R as DesignR
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.net.Uri
import android.text.format.DateFormat
import app.arsenal.ArsenalActivity
import app.arsenal.tracker.PRICES
import uk.akane.omni.R
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

/** A channel's sound is fixed once it is made, so a new sound needs a new id. */
const val DOSES = "doses-pills"
private const val OLD_DOSES = "doses"
private const val EVENTS = "events"
private const val STOCK = "stock"

const val ACTION_TAKEN = "app.arsenal.TAKEN"
const val ACTION_SKIP = "app.arsenal.SKIP"
const val ACTION_SNOOZE = "app.arsenal.SNOOZE"
const val EXTRA_MEDICINE = "medicine"
const val EXTRA_DUE = "due"

fun createChannels(context: Context) {
    val manager = context.getSystemService(NotificationManager::class.java)
    manager.createNotificationChannels(
        listOf(
            doseChannel(context),
            NotificationChannel(EVENTS, "Events", NotificationManager.IMPORTANCE_DEFAULT),
            NotificationChannel(STOCK, "Stock and expiry", NotificationManager.IMPORTANCE_DEFAULT),
            NotificationChannel(PRICES, "Price changes", NotificationManager.IMPORTANCE_DEFAULT),
        ),
    )
    // Deleting a channel takes its notices down, so wait until none are showing.
    if (manager.activeNotifications.none { it.notification.channelId == OLD_DOSES }) {
        manager.deleteNotificationChannel(OLD_DOSES)
    }
}

/** Sounds like pills shaken in a bottle. */
private fun doseChannel(context: Context) =
    NotificationChannel(DOSES, "Medicine doses", NotificationManager.IMPORTANCE_HIGH).apply {
        setSound(
            // By name: the number of a resource can change from one build to the next.
            Uri.parse("android.resource://${context.packageName}/raw/pill_shake"),
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build(),
        )
    }

private fun medicineTag(id: String) = "medicine:$id"
private val DAMAGED_ID = "damaged".hashCode()
private val UNSAVED_ID = "unsaved".hashCode()

private fun doseId(dose: Dose) = "dose|${dose.medicineId}|${dose.due}".hashCode()

private fun builder(context: Context, channel: String, title: String, text: String) =
    Notification.Builder(context, channel)
        .setSmallIcon(R.drawable.ic_notifications)
        .setColor(context.getColor(DesignR.color.arsenal_red))
        .setContentTitle(title)
        .setContentText(text)
        .setAutoCancel(true)
        .setContentIntent(openApp(context))

/** Brings the running screen forward instead of opening a second copy of it. */
fun openApp(context: Context): PendingIntent = PendingIntent.getActivity(
    context, 0,
    Intent(context, ArsenalActivity::class.java)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
)

/** [medicine] is the one the notice is about, so that deleting it can take the notice down. */
private fun post(context: Context, id: Int, notification: Notification.Builder, medicine: String? = null) =
    context.getSystemService(NotificationManager::class.java)
        .notify(medicine?.let(::medicineTag), id, notification.build())

fun cancelDoseNotification(context: Context, dose: Dose) =
    context.getSystemService(NotificationManager::class.java).cancel(medicineTag(dose.medicineId), doseId(dose))

fun cancelMedicineNotifications(context: Context, medicineId: String) {
    val manager = context.getSystemService(NotificationManager::class.java)
    manager.activeNotifications
        .filter { it.tag == medicineTag(medicineId) }
        .forEach { manager.cancel(it.tag, it.id) }
}

fun announceDamaged(context: Context) {
    val text = "The data file cannot be read. Open Arsenal and import a backup."
    post(context, DAMAGED_ID, builder(context, DOSES, "Reminders are off", text).setOnlyAlertOnce(true))
}

fun announceUnsaved(context: Context) {
    val text = "Free some space on the phone, then try again."
    post(context, UNSAVED_ID, builder(context, DOSES, "Arsenal could not save", text).setOnlyAlertOnce(true))
}

private fun action(context: Context, dose: Dose, action: String, label: String): Notification.Action {
    val intent = Intent(context, ActionReceiver::class.java)
        .setAction(action)
        // The data URI keeps the buttons of different doses apart.
        .setData(Uri.parse("arsenal://dose/${Uri.encode(dose.medicineId)}/${dose.due}"))
        .putExtra(EXTRA_MEDICINE, dose.medicineId)
        .putExtra(EXTRA_DUE, dose.due.toString())
    val pending = PendingIntent.getBroadcast(
        context, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
    return Notification.Action.Builder(null, label, pending).build()
}

fun announce(context: Context, data: AppData, due: Due) {
    when (due) {
        is Due.DoseDue -> {
            val m = data.medicines.firstOrNull { it.id == due.dose.medicineId } ?: return
            val day = due.dose.due.toLocalDate()
            val time = due.dose.due.toLocalTime().format(
                DateTimeFormatter.ofPattern(if (DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm a"),
            )
            val on = when (day) {
                LocalDate.now() -> ""
                LocalDate.now().minusDays(1) -> "yesterday "
                else -> day.format(DateTimeFormatter.ofPattern("d MMM "))
            }
            val text = listOf("Due $on$time", doseLine(m), m.note).filter { it.isNotBlank() }.joinToString(" · ")
            post(
                context, doseId(due.dose),
                builder(context, DOSES, m.name, text)
                    .setCategory(Notification.CATEGORY_REMINDER)
                    // Opening the app must not remove the only reminder of an unmarked dose.
                    .setAutoCancel(false)
                    .setShowWhen(true)
                    .setWhen(due.dose.due.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli())
                    .addAction(action(context, due.dose, ACTION_TAKEN, "Taken"))
                    .addAction(action(context, due.dose, ACTION_SKIP, "Skip"))
                    .addAction(action(context, due.dose, ACTION_SNOOZE, "Snooze 15 min")),
                m.id,
            )
        }

        is Due.EventDue -> {
            val e = data.events.firstOrNull { it.id == due.eventId } ?: return
            val on = due.at.toLocalDate().plusDays(due.daysBefore.toLong())
            val text = eventNoticeText(on, LocalDate.now())
            post(context, "event|${e.id}|${due.daysBefore}".hashCode(), builder(context, EVENTS, e.title, text))
        }

        is Due.ExpiryDue -> {
            val m = data.medicines.firstOrNull { it.id == due.medicineId } ?: return
            val date = due.at.toLocalDate().plusDays(due.daysLeft.toLong())
            val left = ChronoUnit.DAYS.between(LocalDate.now(), date)
            val text = when {
                left < 0 -> "Expired"
                left == 0L -> "Expires today"
                else -> "Expires in $left days"
            }
            post(context, "expiry|${m.id}".hashCode(), builder(context, STOCK, m.name, text), m.id)
        }
    }
}

fun announceLowStock(context: Context, m: Medicine) {
    post(context, "stock|${m.id}".hashCode(), builder(context, STOCK, m.name, "Low stock: ${m.stock} ${if (m.stock == 1) m.form.one else m.form.many} left"), m.id)
}
