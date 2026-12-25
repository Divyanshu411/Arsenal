package app.arsenal.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import app.arsenal.Screen
import app.arsenal.reminders.DoseStatus
import app.arsenal.reminders.TodayState
import app.arsenal.reminders.markDose
import app.arsenal.reminders.today
import app.arsenal.reminders.upcoming
import app.arsenal.reminders.ui.ImportButton
import app.arsenal.reminders.ui.daysLeftText
import app.arsenal.reminders.ui.rememberNow
import app.arsenal.reminders.ui.stateStamp
import app.arsenal.reminders.ui.timeText
import app.arsenal.store
import java.time.format.DateTimeFormatter

private val tools = listOf(
    "Compass" to "Which way is north.",
    "Level" to "Is it straight?",
    "Ruler" to "Measure small things.",
    "Flashlight" to "Light it up.",
)

/** One tile for each group: medicine, events, tools. */
@Composable
fun HomeScreen(onOpen: (Screen) -> Unit) {
    val context = LocalContext.current
    val data by context.store.data.collectAsState()
    val now = rememberNow()
    val colors = Arsenal.colors
    val type = MaterialTheme.typography

    Page {
        Text(
            buildAnnotatedString {
                append("ARSENAL")
                withStyle(SpanStyle(color = colors.red)) { append("✳") }
            },
            style = type.titleLarge,
            color = colors.ink,
        )
        HorizontalDivider(thickness = 3.dp, color = colors.ink)

        if (context.store.damaged) {
            Panel(Modifier.fillMaxWidth(), color = colors.red) {
                Text("The data file cannot be read.", style = type.titleMedium, color = colors.ink)
                Text("It has been left untouched. Import a backup to carry on.", style = type.bodyMedium, color = colors.ink)
                ImportButton()
            }
        }

        Panel(Modifier.fillMaxWidth(), color = colors.yellow) {
            Label(now.format(DateTimeFormatter.ofPattern("EEEE · d MMMM")))
            Spacer(Modifier.height(10.dp))
            Text("Make today\ncount.", style = type.headlineLarge, color = colors.ink)
        }

        // A damaged file is never written over, so anything added now would be lost.
        if (!context.store.damaged) {
            val doses = today(data, now)
            val next = doses.firstOrNull { it.second == TodayState.DUE || it.second == TodayState.MISSED }
                ?: doses.firstOrNull { it.second == TodayState.UPCOMING }
            val medicine = next?.let { n -> data.medicines.firstOrNull { it.id == n.first.medicineId } }
            Panel(Modifier.fillMaxWidth(), color = colors.leaf, onClick = { onOpen(Screen.Medicine) }) {
                Label("Medicine")
                Spacer(Modifier.height(8.dp))
                if (next != null && medicine != null) {
                    Text(medicine.name, style = type.titleLarge, color = colors.ink)
                    Text(timeText(context, next.first.due.toLocalTime()), style = type.bodyMedium, color = colors.ink)
                    stateStamp(next.second)
                    Spacer(Modifier.height(8.dp))
                    InkButton("Mark taken", { markDose(context, next.first, DoseStatus.TAKEN) })
                } else {
                    Text("Nothing due", style = type.titleLarge, color = colors.ink)
                    Text("Today's doses, your list, history.", style = type.bodyMedium, color = colors.ink)
                }
            }

            Panel(Modifier.fillMaxWidth(), onClick = { onOpen(Screen.Events) }) {
                Label("Events")
                Spacer(Modifier.height(8.dp))
                val event = upcoming(data, now.toLocalDate()).firstOrNull { it.second != null }
                Text(event?.first?.title ?: "Nothing coming up", style = type.titleLarge, color = colors.ink)
                Text(
                    if (event != null) daysLeftText(event.second) else "Birthdays, renewals, trips.",
                    style = type.bodyMedium,
                    color = colors.ink,
                )
            }
        }

        Panel(Modifier.fillMaxWidth(), color = colors.sky, onClick = { onOpen(Screen.Tools) }) {
            Label("Tools")
            Spacer(Modifier.height(8.dp))
            Text("Toolbox", style = type.titleLarge, color = colors.ink)
            Text("Compass, level, ruler, flashlight.", style = type.bodyMedium, color = colors.ink)
        }
    }
}

@Composable
fun ToolsScreen(onBack: () -> Unit, onTool: (Int) -> Unit) {
    val type = MaterialTheme.typography
    Page("Tools", onBack) {
        tools.chunked(2).forEachIndexed { row, pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(Arsenal.gap)) {
                pair.forEachIndexed { column, (name, line) ->
                    val id = row * 2 + column
                    Panel(Modifier.weight(1f), onClick = { onTool(id) }) {
                        Label("Tool 0${id + 1}")
                        Spacer(Modifier.height(8.dp))
                        Text(name, style = type.titleMedium)
                        Text(line, style = type.bodyMedium, minLines = 2)
                    }
                }
            }
        }
    }
}
