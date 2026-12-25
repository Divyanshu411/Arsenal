package app.arsenal.reminders.ui

import app.arsenal.design.R as DesignR
import uk.akane.omni.R
import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.text.format.DateFormat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import app.arsenal.reminders.DOSES
import app.arsenal.ui.Arsenal
import app.arsenal.ui.InkButton
import app.arsenal.ui.Panel
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/** "08:30" or "8:30 AM", following the phone's setting. */
fun timeText(context: Context, time: LocalTime): String =
    time.format(DateTimeFormatter.ofPattern(if (DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm a"))

fun timeText(context: Context, minute: Int): String = timeText(context, LocalTime.of(minute / 60, minute % 60))

/** Asks for notification permission once, and says so plainly while reminders cannot appear. */
@Composable
fun NotificationGate() {
    val context = LocalContext.current
    var answers by remember { mutableStateOf(0) }
    var asked by rememberSaveable { mutableStateOf(false) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { answers++ }
    LaunchedEffect(Unit) {
        if (!asked && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            asked = true
            ask.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    // Read again after the dialog and after returning from settings.
    val focused = LocalWindowInfo.current.isWindowFocused
    val manager = context.getSystemService(NotificationManager::class.java)
    val enabled = remember(focused, answers) { manager.areNotificationsEnabled() }
    val dosesBlocked = remember(focused, answers) {
        manager.getNotificationChannel(DOSES)?.importance == NotificationManager.IMPORTANCE_NONE
    }
    if (!enabled || dosesBlocked) {
        Panel(Modifier.fillMaxWidth(), color = Arsenal.colors.red) {
            Text(
                if (!enabled) {
                    "Notifications are off, so reminders will not appear."
                } else {
                    "Medicine dose notifications are blocked, so doses will not appear."
                },
                style = MaterialTheme.typography.titleMedium,
                color = Arsenal.colors.ink,
            )
            InkButton(
                "Open settings",
                {
                    val screen = if (!enabled) {
                        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    } else {
                        Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
                            .putExtra(Settings.EXTRA_CHANNEL_ID, DOSES)
                    }
                    context.startActivity(screen.putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
                },
                color = Arsenal.colors.surface,
                icon = DesignR.drawable.ic_ui_settings,
            )
        }
    }
}
