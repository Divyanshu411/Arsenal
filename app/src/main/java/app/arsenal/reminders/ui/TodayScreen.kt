package app.arsenal.reminders.ui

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
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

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
fun stateStamp(state: TodayState) = when (state) {
    TodayState.TAKEN -> Stamp("Taken ✓", Arsenal.colors.leaf)
    TodayState.SKIPPED -> Stamp("Skipped", Arsenal.colors.surface)
    TodayState.DUE -> Stamp("Due now", Arsenal.colors.yellow)
    TodayState.MISSED -> Stamp("Missed", Arsenal.colors.red)
    TodayState.UPCOMING -> Stamp("Up next", Arsenal.colors.sky)
}

@Composable
fun TodayTab(data: AppData, onOpen: (Screen) -> Unit) {
    val context = LocalContext.current
    val now = rememberNow()
    val doses = today(data, now)
    var marked by remember { mutableLongStateOf(0L) }
    // A second tap on a button that has just moved must not mark something else.
    fun once(action: () -> Unit) {
        if (SystemClock.uptimeMillis() - marked > 1000) {
            marked = SystemClock.uptimeMillis()
            action()
        }
    }

    if (doses.isEmpty()) {
        Panel(Modifier.fillMaxWidth()) {
            Text("No doses today.", style = MaterialTheme.typography.bodyLarge)
        }
    }
    doses.forEach { (dose, state) ->
        val medicine = data.medicines.firstOrNull { it.id == dose.medicineId } ?: return@forEach
        Panel(Modifier.fillMaxWidth()) {
            ArtIcon(formIcon(medicine.form))
            val yesterday = if (dose.due.toLocalDate() < now.toLocalDate()) "Yesterday · " else ""
            Label(yesterday + timeText(context, dose.due.toLocalTime()))
            Text(medicine.name, style = MaterialTheme.typography.titleLarge)
            val line = listOf(doseLine(medicine), medicine.note).filter { it.isNotBlank() }.joinToString(" · ")
            Text(line, style = MaterialTheme.typography.bodyMedium)
            stateStamp(state)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (state != TodayState.TAKEN) {
                    InkButton("Taken", { once { markDose(context, dose, DoseStatus.TAKEN) } })
                }
                if (state != TodayState.SKIPPED) {
                    InkButton("Skip", { once { markDose(context, dose, DoseStatus.SKIPPED) } }, color = Arsenal.colors.surface)
                }
                if (state == TodayState.TAKEN || state == TodayState.SKIPPED) {
                    InkButton("Undo", { once { edit(context) { unmark(it, dose) } } }, color = Arsenal.colors.surface)
                }
            }
        }
    }

    val days = streak(data, now.toLocalDate())
    Panel(Modifier.fillMaxWidth(), color = Arsenal.colors.sky) {
        Label("Little wins")
        Text(
            if (days == 0) "No streak yet" else "$days day streak ✦",
            style = MaterialTheme.typography.titleLarge,
        )
        Text(
            if (days == 0) "Take every dose today to start one." else "You're showing up for yourself.",
            style = MaterialTheme.typography.bodyMedium,
        )
    }
    Panel(Modifier.fillMaxWidth(), color = Arsenal.colors.yellow, onClick = { onOpen(Screen.Editor(null)) }) {
        Label("Make it a habit")
        Text("+ Add reminder", style = MaterialTheme.typography.titleLarge)
        Text("Name, time, repeat days, note.", style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
fun HistoryTab(data: AppData) {
    val context = LocalContext.current
    val oldest = LocalDate.now().minusDays(app.arsenal.reminders.HISTORY_DAYS)
    val days = data.log
        .map { LocalDateTime.parse(it.due) to it }
        .filter { it.first.toLocalDate() >= oldest }
        .sortedByDescending { it.first }
        .groupBy { it.first.toLocalDate() }

    if (days.isEmpty()) {
        Panel(Modifier.fillMaxWidth()) {
            Text("Doses you mark as taken or skipped show here for 30 days.", style = MaterialTheme.typography.bodyLarge)
        }
    }
    days.forEach { (day, entries) ->
        Panel(Modifier.fillMaxWidth()) {
            Label(day.format(DateTimeFormatter.ofPattern("EEEE · d MMMM")))
            entries.forEach { (due, log) ->
                val name = data.medicines.firstOrNull { it.id == log.medicineId }?.name ?: "Deleted medicine"
                Text("${timeText(context, due.toLocalTime())}  $name", style = MaterialTheme.typography.bodyLarge)
                stateStamp(if (log.status == DoseStatus.TAKEN) TodayState.TAKEN else TodayState.SKIPPED)
            }
        }
    }
}
