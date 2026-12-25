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
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import app.arsenal.Screen
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private val tools = listOf(
    "Compass" to "Which way is north.",
    "Level" to "Is it straight?",
    "Ruler" to "Measure small things.",
    "Flashlight" to "Light it up.",
)

@Composable
fun HomeScreen(onOpen: (Screen) -> Unit, onTool: (Int) -> Unit) {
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

        Panel(Modifier.fillMaxWidth(), color = colors.yellow) {
            Label(LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE · d MMMM")))
            Spacer(Modifier.height(10.dp))
            Text("Make today\ncount.", style = type.headlineLarge, color = colors.ink)
            Spacer(Modifier.height(8.dp))
            Text("Your corner for the things that keep life moving.", style = type.bodyMedium, color = colors.ink)
        }

        Panel(Modifier.fillMaxWidth(), color = colors.leaf, onClick = { onOpen(Screen.Today) }) {
            Label("Reminders")
            Spacer(Modifier.height(8.dp))
            Text("Today's doses", style = type.titleLarge, color = colors.ink)
            Text("Taken, skipped and coming up.", style = type.bodyMedium, color = colors.ink)
        }

        Panel(Modifier.fillMaxWidth(), onClick = { onOpen(Screen.Cabinet) }) {
            Label("Medicines")
            Spacer(Modifier.height(8.dp))
            Text("Medicine list", style = type.titleLarge, color = colors.ink)
            Text("What is at home and when it expires.", style = type.bodyMedium, color = colors.ink)
        }

        tools.chunked(2).forEachIndexed { row, pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(Arsenal.gap)) {
                pair.forEachIndexed { column, (name, line) ->
                    val id = row * 2 + column
                    Panel(Modifier.weight(1f), onClick = { onTool(id) }) {
                        Label("Tool 0${id + 1}")
                        Spacer(Modifier.height(8.dp))
                        Text(name, style = type.titleMedium, color = colors.ink)
                        Text(line, style = type.bodyMedium, color = colors.ink, minLines = 2)
                    }
                }
            }
        }
    }
}
