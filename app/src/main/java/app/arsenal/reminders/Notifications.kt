package app.arsenal.reminders

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import app.arsenal.ArsenalActivity
import uk.akane.omni.R

private const val DOSES = "doses"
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
            NotificationChannel(DOSES, "Medicine doses", NotificationManager.IMPORTANCE_HIGH),
            NotificationChannel(EVENTS, "Events", NotificationManager.IMPORTANCE_DEFAULT),
            NotificationChannel(STOCK, "Stock and expiry", NotificationManager.IMPORTANCE_DEFAULT),
        ),
    )
}

private fun doseId(dose: Dose) = "dose|${dose.medicineId}|${dose.due}".hashCode()

private fun builder(context: Context, channel: String, title: String, text: String) =
    Notification.Builder(context, channel)
        .setSmallIcon(R.drawable.ic_notifications)
        .setColor(context.getColor(R.color.arsenal_red))
        .setContentTitle(title)
        .setContentText(text)
        .setAutoCancel(true)
        .setContentIntent(
            PendingIntent.getActivity(
                context, 0, Intent(context, ArsenalActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
            ),
        )

private fun post(context: Context, id: Int, notification: Notification.Builder) =
    context.getSystemService(NotificationManager::class.java).notify(id, notification.build())

fun cancelDoseNotification(context: Context, dose: Dose) =
    context.getSystemService(NotificationManager::class.java).cancel(doseId(dose))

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
            val text = listOf(m.dose, m.note).filter { it.isNotBlank() }.joinToString(" · ")
            post(
                context, doseId(due.dose),
                builder(context, DOSES, m.name, text)
                    .setCategory(Notification.CATEGORY_REMINDER)
                    .addAction(action(context, due.dose, ACTION_TAKEN, "Taken"))
                    .addAction(action(context, due.dose, ACTION_SKIP, "Skip"))
                    .addAction(action(context, due.dose, ACTION_SNOOZE, "Snooze 10 min")),
            )
        }

        is Due.EventDue -> {
            val e = data.events.firstOrNull { it.id == due.eventId } ?: return
            val text = when (due.daysBefore) {
                0 -> "Today"
                1 -> "Tomorrow"
                else -> "In ${due.daysBefore} days"
            }
            post(context, "event|${e.id}|${due.daysBefore}".hashCode(), builder(context, EVENTS, e.title, text))
        }

        is Due.ExpiryDue -> {
            val m = data.medicines.firstOrNull { it.id == due.medicineId } ?: return
            val text = if (due.daysLeft == 0) "Expires today" else "Expires in ${due.daysLeft} days"
            post(context, "expiry|${m.id}".hashCode(), builder(context, STOCK, m.name, text))
        }
    }
}

fun announceLowStock(context: Context, m: Medicine) {
    post(context, "stock|${m.id}".hashCode(), builder(context, STOCK, m.name, "Low stock: ${m.stock} left"))
}
