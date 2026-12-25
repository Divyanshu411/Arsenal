package app.arsenal.ui

import android.os.SystemClock
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import app.arsenal.reminders.nextDose
import app.arsenal.reminders.today
import app.arsenal.reminders.upcoming
import app.arsenal.reminders.ui.ImportButton
import app.arsenal.reminders.ui.daysLeftText
import app.arsenal.reminders.ui.rememberNow
import app.arsenal.reminders.ui.stateStamp
import app.arsenal.reminders.ui.timeText
import app.arsenal.store
import java.time.format.DateTimeFormatter
import uk.akane.omni.R

/** [screen] is one of ours; without it the tool is one of Omni's, known by its place in the list. */
private class Tool(val name: String, val line: String, val icon: Int, val screen: Screen? = null)

private val tools = listOf(
    Tool("Compass", "Which way is north.", R.drawable.ic_art_compass),
    Tool("Level", "Is it straight?", R.drawable.ic_art_level),
    Tool("Ruler", "Measure small things.", R.drawable.ic_art_ruler),
    Tool("Flashlight", "Light it up.", R.drawable.ic_art_flashlight),
    Tool("Wheel", "Let fate pick.", R.drawable.ic_art_wheel, Screen.Wheel),
)

/** One tile for each group: medicine, events, tools. */
@OptIn(ExperimentalLayoutApi::class)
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

        // Two rows: medicine and events, then the tools.
        // A damaged file is never written over, so anything added now would be lost.
        if (!context.store.damaged) {
            Row(
                Modifier.height(IntrinsicSize.Max),
                horizontalArrangement = Arrangement.spacedBy(Arsenal.gap),
            ) {
                val next = nextDose(today(data, now))
                val medicine = next?.let { n -> data.medicines.firstOrNull { it.id == n.first.medicineId } }
                var marked by remember { mutableLongStateOf(0L) }
                Panel(
                    Modifier.weight(1f).fillMaxHeight(),
                    color = colors.leaf,
                    onClick = { onOpen(Screen.Medicine) },
                ) {
                    ArtIcon(R.drawable.ic_art_medicine, 72.dp)
                    Label("Medicine")
                    if (next != null && medicine != null) {
                        Text(medicine.name, style = type.titleMedium, color = colors.ink)
                        Text(timeText(context, next.first.due.toLocalTime()), style = type.bodyMedium, color = colors.ink)
                        stateStamp(next.second)
                        if (next.second != TodayState.UPCOMING) {
                            Spacer(Modifier.height(8.dp))
                            InkButton("Taken", {
                                // The tile moves on to the next dose; a double tap must not mark that too.
                                if (SystemClock.uptimeMillis() - marked > 1000) {
                                    marked = SystemClock.uptimeMillis()
                                    markDose(context, next.first, DoseStatus.TAKEN)
                                }
                            })
                        }
                    } else {
                        Text("Nothing due", style = type.titleMedium, color = colors.ink)
                        Text("Doses, list, history.", style = type.bodyMedium, color = colors.ink)
                    }
                }

                val event = upcoming(data, now.toLocalDate()).firstOrNull { it.second != null }
                Panel(Modifier.weight(1f).fillMaxHeight(), onClick = { onOpen(Screen.Events) }) {
                    ArtIcon(event?.let { eventIcon(it.first.icon) } ?: R.drawable.ic_art_events, 72.dp)
                    Label("Events")
                    Text(event?.first?.title ?: "Nothing coming up", style = type.titleMedium, color = colors.ink)
                    Text(
                        if (event != null) daysLeftText(event.second) else "Birthdays, trips.",
                        style = type.bodyMedium,
                        color = colors.ink,
                    )
                }
            }
        }

        Panel(Modifier.fillMaxWidth(), color = colors.sky, onClick = { onOpen(Screen.Tools) }) {
            Label("Tools")
            Spacer(Modifier.height(8.dp))
            FlowRow(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                tools.forEach { ArtIcon(it.icon, 44.dp) }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                tools.joinToString(", ") { it.name.lowercase() }.replaceFirstChar(Char::uppercase) + ".",
                style = type.bodyMedium,
                color = colors.ink,
            )
        }
    }
}

@Composable
fun ToolsScreen(onBack: () -> Unit, onTool: (Int) -> Unit, onOpen: (Screen) -> Unit) {
    val type = MaterialTheme.typography
    Page("Tools", onBack) {
        tools.chunked(2).forEachIndexed { row, pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(Arsenal.gap)) {
                pair.forEachIndexed { column, tool ->
                    val id = row * 2 + column
                    Panel(Modifier.weight(1f), onClick = { tool.screen?.let(onOpen) ?: onTool(id) }) {
                        ArtIcon(tool.icon, 72.dp)
                        Text(tool.name, style = type.titleMedium)
                        Text(tool.line, style = type.bodyMedium, minLines = 2)
                    }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}
