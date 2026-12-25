package app.arsenal.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import java.time.LocalDateTime

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = fire(context)
}

/** Restart, app update, and clock or time zone changes all lose or shift the alarm. */
class SystemReceiver : BroadcastReceiver() {
    private val handled = setOf(
        Intent.ACTION_BOOT_COMPLETED,
        Intent.ACTION_MY_PACKAGE_REPLACED,
        Intent.ACTION_TIME_CHANGED,
        Intent.ACTION_TIMEZONE_CHANGED,
    )

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action in handled) fire(context)
    }
}

class ActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val medicine = intent.getStringExtra(EXTRA_MEDICINE) ?: return
        val due = intent.getStringExtra(EXTRA_DUE) ?: return
        val dose = Dose(medicine, LocalDateTime.parse(due))
        when (intent.action) {
            ACTION_TAKEN -> markDose(context, dose, DoseStatus.TAKEN)
            ACTION_SKIP -> markDose(context, dose, DoseStatus.SKIPPED)
            ACTION_SNOOZE -> snoozeDose(context, dose)
        }
    }
}
