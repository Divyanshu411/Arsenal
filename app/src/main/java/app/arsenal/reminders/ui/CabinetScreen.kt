package app.arsenal.reminders.ui

import app.arsenal.design.R as DesignR
import java.time.LocalDateTime
import app.arsenal.reminders.restore
import app.arsenal.reminders.finish
import app.arsenal.reminders.edit
import androidx.compose.ui.platform.LocalContext
import uk.akane.omni.R
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.arsenal.Screen
import app.arsenal.reminders.AppData
import app.arsenal.reminders.ExpiryState
import app.arsenal.reminders.Medicine
import app.arsenal.reminders.cabinet
import app.arsenal.reminders.doseLine
import app.arsenal.reminders.expiryState
import app.arsenal.reminders.isLow
import app.arsenal.ui.ArtIcon
import app.arsenal.ui.Arsenal
import app.arsenal.ui.formIcon
import app.arsenal.ui.Field
import app.arsenal.ui.InkButton
import app.arsenal.ui.Label
import app.arsenal.ui.Panel
import app.arsenal.ui.Stamp
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** Every medicine owned; finished ones wait in a list that is closed until asked for. */
@Composable
fun StorageTab(data: AppData, onOpen: (Screen) -> Unit) {
    val context = LocalContext.current
    var query by rememberSaveable { mutableStateOf("") }
    var showFinished by rememberSaveable { mutableStateOf(false) }

    InkButton(
        "Add medicine", { onOpen(Screen.Editor(null)) },
        Modifier.fillMaxWidth(), color = Arsenal.colors.yellow, icon = DesignR.drawable.ic_ui_add,
    )
    if (data.medicines.isEmpty()) {
        Panel(Modifier.fillMaxWidth()) {
            Text("Nothing here yet.", style = MaterialTheme.typography.bodyLarge)
        }
    } else {
        Field(query, { query = it }, "Search")
        val (finished, owned) = cabinet(data, query).partition { it.finished }
        if (owned.isEmpty() && query.isNotBlank() && finished.isEmpty()) {
            Text("No medicine matches.", style = MaterialTheme.typography.bodyLarge)
        }
        owned.forEach { m ->
            MedicineRow(m, "Mark finished", DesignR.drawable.ic_ui_check, { onOpen(Screen.Editor(m.id)) }) {
                edit(context) { finish(it, m.id) }
            }
        }
        if (finished.isNotEmpty()) {
            InkButton(
                (if (showFinished) "Hide finished" else "Finished") + " · ${finished.size}",
                { showFinished = !showFinished },
                Modifier.fillMaxWidth(), color = Arsenal.colors.surface, icon = DesignR.drawable.ic_ui_list,
            )
            if (showFinished) finished.forEach { m ->
                MedicineRow(m, "Restore", DesignR.drawable.ic_ui_undo, { onOpen(Screen.Editor(m.id)) }) {
                    edit(context) { restore(it, m.id, LocalDateTime.now()) }
                }
            }
        }
    }
    BackupSection()
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MedicineRow(m: Medicine, action: String, actionIcon: Int, onClick: () -> Unit, onAction: () -> Unit) {
    val expiry = expiryState(m, LocalDate.now())
    Panel(Modifier.fillMaxWidth(), color = if (m.finished) Arsenal.colors.paper else Arsenal.colors.surface, onClick = onClick) {
        ArtIcon(formIcon(m.form), greyed = m.finished)
        Text(m.name, style = MaterialTheme.typography.titleLarge)
        if (m.purpose.isNotBlank()) Text("For " + m.purpose, style = MaterialTheme.typography.bodyLarge)
        val amount = if (m.schedule != null) doseLine(m) else m.dose
        if (amount.isNotBlank()) Text(amount, style = MaterialTheme.typography.bodyMedium)
        val facts = listOfNotNull(
            m.expiry?.let { "Exp " + LocalDate.parse(it).format(DateTimeFormatter.ofPattern("MM/yyyy")) },
            m.packets?.let { "$it ${if (it == 1) "packet" else "packets"}" },
            m.stock?.let { "$it ${if (it == 1) m.form.one else m.form.many} left" },
        )
        if (facts.isNotEmpty()) Label(facts.joinToString("  ·  "))
        if (!m.finished && (expiry == ExpiryState.EXPIRED || expiry == ExpiryState.SOON || isLow(m))) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (expiry == ExpiryState.EXPIRED) Stamp("Expired", Arsenal.colors.red)
                if (expiry == ExpiryState.SOON) Stamp("Expires soon", Arsenal.colors.yellow)
                if (isLow(m)) Stamp("Low stock", Arsenal.colors.sky)
            }
        }
        InkButton(action, onAction, color = Arsenal.colors.surface, icon = actionIcon)
    }
}
