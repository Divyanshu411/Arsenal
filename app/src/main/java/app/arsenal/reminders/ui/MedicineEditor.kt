package app.arsenal.reminders.ui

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
import app.arsenal.reminders.Repeat
import app.arsenal.reminders.changedSchedule
import app.arsenal.reminders.edit
import app.arsenal.reminders.expiryFromMonth
import app.arsenal.store
import app.arsenal.ui.Arsenal
import app.arsenal.ui.Chip
import app.arsenal.ui.DateButton
import app.arsenal.ui.Field
import app.arsenal.ui.InkButton
import app.arsenal.ui.InkDialog
import app.arsenal.ui.Label
import app.arsenal.ui.Page
import app.arsenal.ui.Panel
import app.arsenal.ui.TimeDialog
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.UUID

private val weekdayNames = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")

private fun ints(text: String) = text.split(',').mapNotNull { it.toIntOrNull() }

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MedicineEditor(medicineId: String?, onBack: () -> Unit) {
    val context = LocalContext.current
    val old = remember { context.store.data.value.medicines.firstOrNull { it.id == medicineId } }
    val schedule = old?.schedule
    val expiry = old?.expiry?.let(LocalDate::parse)
    val repeat = schedule?.repeat

    var name by rememberSaveable { mutableStateOf(old?.name.orEmpty()) }
    var dose by rememberSaveable { mutableStateOf(old?.dose.orEmpty()) }
    var note by rememberSaveable { mutableStateOf(old?.note.orEmpty()) }
    var month by rememberSaveable { mutableStateOf(expiry?.monthValue?.toString().orEmpty()) }
    var year by rememberSaveable { mutableStateOf(expiry?.year?.toString().orEmpty()) }
    var stock by rememberSaveable { mutableStateOf(old?.stock?.toString().orEmpty()) }
    var perDose by rememberSaveable { mutableStateOf((old?.perDose ?: 1).toString()) }
    var lowAt by rememberSaveable { mutableStateOf((old?.lowStockAt ?: 5).toString()) }
    var remind by rememberSaveable { mutableStateOf(schedule != null) }
    var times by rememberSaveable { mutableStateOf(schedule?.times?.joinToString(",").orEmpty()) }
    var kind by rememberSaveable {
        mutableStateOf(if (repeat is Repeat.Weekdays) 1 else if (repeat is Repeat.EveryDays) 2 else 0)
    }
    var weekdays by rememberSaveable {
        mutableStateOf((repeat as? Repeat.Weekdays)?.days?.joinToString(",").orEmpty())
    }
    var every by rememberSaveable { mutableStateOf(((repeat as? Repeat.EveryDays)?.n ?: 2).toString()) }
    var end by rememberSaveable { mutableStateOf(schedule?.end) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    var pickingTime by rememberSaveable { mutableStateOf(false) }
    var deleting by rememberSaveable { mutableStateOf(false) }

    fun save() {
        val m = month.toIntOrNull()
        val y = year.toIntOrNull()
        val rule = when (kind) {
            1 -> Repeat.Weekdays(ints(weekdays).toSet())
            2 -> Repeat.EveryDays(every.toIntOrNull() ?: 0)
            else -> Repeat.Daily
        }
        error = when {
            name.isBlank() -> "Give the medicine a name."
            (month.isNotEmpty() || year.isNotEmpty()) &&
                (m == null || m !in 1..12 || y == null || y !in 2000..2100) ->
                "Expiry needs a month (1 to 12) and a four digit year."
            (perDose.toIntOrNull() ?: 0) < 1 -> "Amount per dose must be at least 1."
            remind && ints(times).isEmpty() -> "Add at least one reminder time."
            remind && rule is Repeat.Weekdays && rule.days.isEmpty() -> "Choose at least one weekday."
            remind && rule is Repeat.EveryDays && rule.n < 1 -> "Days between doses must be at least 1."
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
            perDose = perDose.toInt(),
            lowStockAt = lowAt.toIntOrNull() ?: 5,
            schedule = if (remind) {
                changedSchedule(schedule, ints(times), rule, end, LocalDateTime.now())
            } else {
                null
            },
        )
        edit(context) { data ->
            val others = data.medicines.filterNot { it.id == medicine.id }
            data.copy(medicines = others + medicine)
        }
        onBack()
    }

    Page(if (old == null) "Add medicine" else "Edit medicine", onBack) {
        Field(name, { name = it }, "Name")
        Field(dose, { dose = it }, "Dose, such as 1 tablet")
        Field(note, { note = it }, "Note, such as after food")

        Label("Expiry, as printed on the pack")
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Field(month, { month = it }, "Month", Modifier.weight(1f), number = true)
            Field(year, { year = it }, "Year", Modifier.weight(1f), number = true)
        }

        Label("Stock")
        Field(stock, { stock = it }, "How many left (optional)", number = true)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Field(perDose, { perDose = it }, "Per dose", Modifier.weight(1f), number = true)
            Field(lowAt, { lowAt = it }, "Warn at", Modifier.weight(1f), number = true)
        }

        Chip("Remind me", remind) { remind = !remind }
        if (remind) {
            Panel(Modifier.fillMaxWidth()) {
                Label("Times (tap one to remove it)")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ints(times).sorted().forEach { t ->
                        InkButton(
                            timeText(context, t) + "  ✕",
                            { times = (ints(times) - t).joinToString(",") },
                            color = Arsenal.colors.surface,
                        )
                    }
                    InkButton("+ Time", { pickingTime = true }, color = Arsenal.colors.yellow)
                }
                Label("Repeat")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Every day", "Weekdays", "Every N days").forEachIndexed { i, text ->
                        Chip(text, kind == i) { kind = i }
                    }
                }
                if (kind == 1) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        weekdayNames.forEachIndexed { i, text ->
                            val day = i + 1
                            val chosen = day in ints(weekdays)
                            Chip(text, chosen) {
                                weekdays = (if (chosen) ints(weekdays) - day else ints(weekdays) + day).joinToString(",")
                            }
                        }
                    }
                }
                if (kind == 2) Field(every, { every = it }, "Days between doses", number = true)
                Label("Last day (optional)")
                DateButton(end?.let(LocalDate::parse), "No end date") { end = it.toString() }
                if (end != null) InkButton("Clear end date", { end = null }, color = Arsenal.colors.surface)
            }
        }

        error?.let { Panel(Modifier.fillMaxWidth(), color = Arsenal.colors.red) { Text(it) } }
        InkButton("Save", ::save, Modifier.fillMaxWidth())
        if (old != null) {
            InkButton("Delete", { deleting = true }, Modifier.fillMaxWidth(), color = Arsenal.colors.surface)
        }
    }

    if (pickingTime) {
        TimeDialog(
            onPick = { times = (ints(times) + it).distinct().joinToString(","); pickingTime = false },
            onDismiss = { pickingTime = false },
        )
    }
    if (deleting && old != null) {
        InkDialog(
            title = "Delete ${old.name}?",
            confirm = "Delete",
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
