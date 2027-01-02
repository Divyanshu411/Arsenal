package app.arsenal.reminders.ui

import app.arsenal.design.R as DesignR
import android.os.SystemClock
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.dp
import app.arsenal.Screen
import app.arsenal.reminders.AppData
import app.arsenal.reminders.DoseStatus
import app.arsenal.reminders.TodayState
import app.arsenal.reminders.markDose
import app.arsenal.reminders.doseLine
import app.arsenal.reminders.Dose
import app.arsenal.reminders.edit
import app.arsenal.reminders.unmark
import app.arsenal.reminders.streak
import app.arsenal.reminders.today
import app.arsenal.ui.ArtIcon
import app.arsenal.ui.Arsenal
import app.arsenal.ui.formIcon
import app.arsenal.ui.InkButton
import app.arsenal.ui.Label
import app.arsenal.ui.Panel
import app.arsenal.ui.Stamp
import kotlinx.coroutines.delay
import java.time.LocalDateTime

/** The current time, refreshed each minute and whenever the screen comes back. */
@Composable
fun rememberNow(): LocalDateTime {
    val focused = LocalWindowInfo.current.isWindowFocused
    val now by produceState(LocalDateTime.now(), focused) {
        while (true) {
            value = LocalDateTime.now()
            delay(60_000L - System.currentTimeMillis() % 60_000L)
        }
    }
    return now
}

@Composable
fun stateStamp(state: TodayState, upcoming: String = "Up next") = when (state) {
    TodayState.TAKEN -> Stamp("Taken ✓", Arsenal.colors.leaf)
    TodayState.SKIPPED -> Stamp("Skipped", Arsenal.colors.surface)
    TodayState.DUE -> Stamp("Due now", Arsenal.colors.yellow)
    TodayState.MISSED -> Stamp("Missed", Arsenal.colors.red)
    TodayState.UPCOMING -> Stamp(upcoming, Arsenal.colors.sky)
}

/** One dose with how it stands; without [markable] it is only to look at. */
@Composable
fun DosePanel(
    data: AppData,
    dose: Dose,
    state: TodayState,
    time: String,
    markable: Boolean = true,
    onClick: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val medicine = data.medicines.firstOrNull { it.id == dose.medicineId } ?: return
    var marked by remember { mutableLongStateOf(0L) }
    // A second tap on a button that has just moved must not mark something else.
    fun once(action: () -> Unit) {
        if (SystemClock.uptimeMillis() - marked > 1000) {
            marked = SystemClock.uptimeMillis()
            action()
        }
    }

    Panel(Modifier.fillMaxWidth(), onClick = onClick) {
        ArtIcon(formIcon(medicine.form))
        Label(time)
        Text(medicine.name, style = MaterialTheme.typography.titleLarge)
        val line = listOf(doseLine(medicine), medicine.note).filter { it.isNotBlank() }.joinToString(" · ")
        Text(line, style = MaterialTheme.typography.bodyMedium)
        stateStamp(state, if (markable) "Up next" else "Scheduled")
        if (markable) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (state != TodayState.TAKEN) {
                    InkButton("Take", { once { markDose(context, dose, DoseStatus.TAKEN) } }, color = Arsenal.colors.surface, icon = DesignR.drawable.ic_ui_box)
                }
                if (state != TodayState.SKIPPED) {
                    InkButton("Skip", { once { markDose(context, dose, DoseStatus.SKIPPED) } }, color = Arsenal.colors.surface, icon = DesignR.drawable.ic_ui_skip)
                }
                if (state == TodayState.TAKEN || state == TodayState.SKIPPED) {
                    InkButton("Undo", { once { edit(context) { unmark(it, dose) } } }, color = Arsenal.colors.surface, icon = DesignR.drawable.ic_ui_undo)
                }
            }
        }
    }
}

@Composable
fun TodayTab(data: AppData, onOpen: (Screen) -> Unit) {
    val context = LocalContext.current
    val now = rememberNow()
    val doses = today(data, now)

    if (doses.isEmpty()) {
        Panel(Modifier.fillMaxWidth()) {
            Text("No doses today.", style = MaterialTheme.typography.bodyLarge)
        }
    }
    doses.forEach { (dose, state) ->
        val yesterday = if (dose.due.toLocalDate() < now.toLocalDate()) "Yesterday · " else ""
        DosePanel(data, dose, state, yesterday + timeText(context, dose.due.toLocalTime())) {
            onOpen(Screen.Reminder(dose.medicineId))
        }
    }

    val days = streak(data, now.toLocalDate())
    Panel(Modifier.fillMaxWidth(), color = Arsenal.colors.sky) {
        Label("Little wins")
        Text(
            if (days == 0) "No streak yet" else "$days day streak ✦",
            style = MaterialTheme.typography.titleLarge,
        )
    }
    InkButton(
        "Add reminder", { onOpen(Screen.Reminder(null)) },
        Modifier.fillMaxWidth(), color = Arsenal.colors.yellow, icon = DesignR.drawable.ic_ui_add,
    )
}
