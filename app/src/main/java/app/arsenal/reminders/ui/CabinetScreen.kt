package app.arsenal.reminders.ui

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

@Composable
fun CabinetTab(data: AppData, onOpen: (Screen) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }

    InkButton(
        "+ Add medicine", { onOpen(Screen.Editor(null)) },
        Modifier.fillMaxWidth(), color = Arsenal.colors.yellow,
    )
    if (data.medicines.isEmpty()) {
        Panel(Modifier.fillMaxWidth()) {
            Text(
                "Nothing here yet. Tap Add medicine to note what is at home.",
                style = MaterialTheme.typography.bodyLarge,
            )
        }
    } else {
        Field(query, { query = it }, "Search")
        val shown = cabinet(data, query)
        if (shown.isEmpty()) Text("No medicine matches.", style = MaterialTheme.typography.bodyLarge)
        shown.forEach { MedicineRow(it) { onOpen(Screen.Editor(it.id)) } }
    }
    BackupSection()
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MedicineRow(m: Medicine, onClick: () -> Unit) {
    val expiry = expiryState(m, LocalDate.now())
    Panel(Modifier.fillMaxWidth(), onClick = onClick) {
        ArtIcon(formIcon(m.form))
        Text(m.name, style = MaterialTheme.typography.titleLarge)
        Text(doseLine(m), style = MaterialTheme.typography.bodyMedium)
        val facts = listOfNotNull(
            m.expiry?.let { "Exp " + LocalDate.parse(it).format(DateTimeFormatter.ofPattern("MM/yyyy")) },
            m.stock?.let { "$it ${if (it == 1) m.form.one else m.form.many} left" },
        )
        if (facts.isNotEmpty()) Label(facts.joinToString("  ·  "))
        if (expiry == ExpiryState.EXPIRED || expiry == ExpiryState.SOON || isLow(m)) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (expiry == ExpiryState.EXPIRED) Stamp("Expired", Arsenal.colors.red)
                if (expiry == ExpiryState.SOON) Stamp("Expires soon", Arsenal.colors.yellow)
                if (isLow(m)) Stamp("Low stock", Arsenal.colors.sky)
            }
        }
    }
}
