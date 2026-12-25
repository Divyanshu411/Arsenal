package app.arsenal.reminders.ui

import app.arsenal.design.R as DesignR
import uk.akane.omni.R
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.arsenal.reminders.Medicine
import app.arsenal.reminders.MedicineForm
import app.arsenal.reminders.savedStock
import app.arsenal.reminders.edit
import app.arsenal.reminders.expiryFromMonth
import app.arsenal.store
import app.arsenal.ui.Arsenal
import app.arsenal.ui.Field
import app.arsenal.ui.IconChoice
import app.arsenal.ui.formIcon
import app.arsenal.ui.InkButton
import app.arsenal.ui.InkDialog
import app.arsenal.ui.Label
import app.arsenal.ui.Page
import app.arsenal.ui.Panel
import java.time.LocalDate
import java.util.UUID

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MedicineEditor(medicineId: String?, onBack: () -> Unit) {
    val context = LocalContext.current
    val old = remember { context.store.data.value.medicines.firstOrNull { it.id == medicineId } }
    val expiry = old?.expiry?.let(LocalDate::parse)

    var name by rememberSaveable { mutableStateOf(old?.name.orEmpty()) }
    var dose by rememberSaveable { mutableStateOf(old?.dose.orEmpty()) }
    var note by rememberSaveable { mutableStateOf(old?.note.orEmpty()) }
    var purpose by rememberSaveable { mutableStateOf(old?.purpose.orEmpty()) }
    var packets by rememberSaveable { mutableStateOf(old?.packets?.toString().orEmpty()) }
    var form by rememberSaveable { mutableStateOf(old?.form ?: MedicineForm.TABLET) }
    // What the stock field showed when the editor opened.
    val stockAtOpen = rememberSaveable { old?.stock?.toString().orEmpty() }
    var month by rememberSaveable { mutableStateOf(expiry?.monthValue?.toString().orEmpty()) }
    var year by rememberSaveable { mutableStateOf(expiry?.year?.toString().orEmpty()) }
    var stock by rememberSaveable { mutableStateOf(old?.stock?.toString().orEmpty()) }
    var lowAt by rememberSaveable { mutableStateOf((old?.lowStockAt ?: 5).toString()) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    var deleting by rememberSaveable { mutableStateOf(false) }

    fun save() {
        val m = month.toIntOrNull()
        val y = year.toIntOrNull()
        error = when {
            name.isBlank() -> "Give the medicine a name."
            (month.isNotEmpty() || year.isNotEmpty()) &&
                (m == null || m !in 1..12 || y == null || y !in 2000..2100) ->
                "Expiry needs a month (1 to 12) and a four digit year."
            else -> null
        }
        if (error != null) return
        val medicine = Medicine(
            id = old?.id ?: UUID.randomUUID().toString(),
            name = name.trim(),
            dose = dose.trim(),
            note = note.trim(),
            expiry = if (m != null && y != null) expiryFromMonth(y, m).toString() else null,
            stock = stock.toIntOrNull(),
            form = form,
            purpose = purpose.trim(),
            packets = packets.toIntOrNull(),
            lowStockAt = lowAt.toIntOrNull() ?: 5,
        )
        edit(context) { data ->
            val current = data.medicines.firstOrNull { it.id == medicine.id }
            val saved = if (current == null) {
                medicine
            } else {
                medicine.copy(
                    stock = savedStock(medicine.stock, stockAtOpen.toIntOrNull(), current.stock),
                    finished = current.finished,
                    // The reminder is set on its own screen.
                    schedule = current.schedule,
                    perDose = current.perDose,
                )
            }
            data.copy(medicines = data.medicines.filterNot { it.id == medicine.id } + saved)
        }
        onBack()
    }

    // "Tablets" and "Pills" start a label; "ml" is never capitalised.
    val unit = if (form == MedicineForm.LIQUID) form.many else form.many.replaceFirstChar(Char::uppercase)

    Page(if (old == null) "Add medicine" else "Edit medicine") {
        Field(name, { name = it }, "Name")
        Field(purpose, { purpose = it }, "What it is for")
        Label("Form")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            MedicineForm.entries.forEach { choice ->
                IconChoice(formIcon(choice), choice.label, form == choice) {
                    // Liquids are counted in ml, so the untouched defaults change with the form.
                    val liquid = choice == MedicineForm.LIQUID
                    if (lowAt == if (liquid) "5" else "20") lowAt = if (liquid) "20" else "5"
                    form = choice
                }
            }
        }
        Field(dose, { dose = it }, "Strength (optional)")
        Field(note, { note = it }, "Note")

        Label("Expiry")
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Field(month, { month = it }, "Month", Modifier.weight(1f), number = true)
            Field(year, { year = it }, "Year", Modifier.weight(1f), number = true)
        }

        Label("Stock")
        Field(packets, { packets = it }, "Packets", number = true)
        Field(stock, { stock = it }, "$unit left", number = true)
        Field(lowAt, { lowAt = it }, "Warn at this many ${form.many} left", number = true)

        error?.let { Panel(Modifier.fillMaxWidth(), color = Arsenal.colors.red) { Text(it) } }
        InkButton("Save", ::save, Modifier.fillMaxWidth(), icon = DesignR.drawable.ic_ui_check)
        if (old != null) {
            InkButton(
                "Delete", { deleting = true }, Modifier.fillMaxWidth(),
                color = Arsenal.colors.surface, icon = DesignR.drawable.ic_ui_trash,
            )
        }
    }

    if (deleting && old != null) {
        InkDialog(
            title = "Delete ${old.name}?",
            confirm = "Delete",
            confirmIcon = DesignR.drawable.ic_ui_trash,
            onConfirm = {
                deleting = false
                edit(context) { data ->
                    data.copy(
                        medicines = data.medicines.filterNot { it.id == old.id },
                        log = data.log.filterNot { it.medicineId == old.id },
                        snoozes = data.snoozes.filterNot { it.medicineId == old.id },
                    )
                }
                onBack()
            },
            onDismiss = { deleting = false },
        ) { Text("Its reminders and history go with it.", style = MaterialTheme.typography.bodyLarge) }
    }
}
