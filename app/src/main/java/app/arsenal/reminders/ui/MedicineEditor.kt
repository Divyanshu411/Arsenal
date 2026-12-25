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
import app.arsenal.reminders.Repeat
import app.arsenal.reminders.changedSchedule
import app.arsenal.reminders.edit
import app.arsenal.reminders.expiryFromMonth
import app.arsenal.store
import app.arsenal.ui.Arsenal
import app.arsenal.ui.Chip
import app.arsenal.ui.DateButton
import app.arsenal.ui.Field
import app.arsenal.ui.IconChoice
import app.arsenal.ui.formIcon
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
    var purpose by rememberSaveable { mutableStateOf(old?.purpose.orEmpty()) }
    var packets by rememberSaveable { mutableStateOf(old?.packets?.toString().orEmpty()) }
    var form by rememberSaveable { mutableStateOf(old?.form ?: MedicineForm.TABLET) }
    // What the stock field showed when the editor opened.
    val stockAtOpen = rememberSaveable { old?.stock?.toString().orEmpty() }
    var first by rememberSaveable {
        mutableStateOf(schedule?.let { it.anchor ?: it.since.take(10) } ?: LocalDate.now().toString())
    }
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
            // A course that has already ended can still be edited; only a newly picked past day is refused.
            remind && end != schedule?.end && end?.let { LocalDate.parse(it) < LocalDate.now() } == true ->
                "The last day is in the past, so no reminder would ring."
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
            perDose = perDose.toInt(),
            lowStockAt = lowAt.toIntOrNull() ?: 5,
            schedule = if (remind) {
                changedSchedule(
                    schedule, ints(times), rule, end, LocalDateTime.now(),
                    if (kind == 2) LocalDate.parse(first) else null,
                )
            } else {
                null
            },
        )
        edit(context) { data ->
            val current = data.medicines.firstOrNull { it.id == medicine.id }
            val saved = if (current == null) {
                medicine
            } else {
                medicine.copy(
                    stock = savedStock(medicine.stock, stockAtOpen.toIntOrNull(), current.stock),
                    finished = current.finished,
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
                    if (perDose == if (liquid) "1" else "5") perDose = if (liquid) "5" else "1"
                    if (lowAt == if (liquid) "5" else "20") lowAt = if (liquid) "20" else "5"
                    form = choice
                }
            }
        }
        Field(perDose, { perDose = it }, "$unit per dose", number = true)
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

        Chip("Remind me", remind) { remind = !remind }
        if (remind) {
            Panel(Modifier.fillMaxWidth()) {
                Label("Times")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ints(times).sorted().forEach { t ->
                        InkButton(
                            timeText(context, t),
                            { times = (ints(times) - t).joinToString(",") },
                            color = Arsenal.colors.surface,
                            icon = DesignR.drawable.ic_ui_close,
                        )
                    }
                    InkButton("Time", { pickingTime = true }, color = Arsenal.colors.yellow, icon = DesignR.drawable.ic_ui_add)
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
                if (kind == 2) {
                    Field(every, { every = it }, "Days between doses", number = true)
                    Label("First day")
                    DateButton(LocalDate.parse(first), "Pick a day") { first = it.toString() }
                }
                Label("Last day")
                DateButton(end?.let(LocalDate::parse), "No end date") { end = it.toString() }
                if (end != null) InkButton("Clear", { end = null }, color = Arsenal.colors.surface, icon = DesignR.drawable.ic_ui_close)
            }
        }

        error?.let { Panel(Modifier.fillMaxWidth(), color = Arsenal.colors.red) { Text(it) } }
        InkButton("Save", ::save, Modifier.fillMaxWidth(), icon = DesignR.drawable.ic_ui_check)
        if (old != null) {
            InkButton(
                "Delete", { deleting = true }, Modifier.fillMaxWidth(),
                color = Arsenal.colors.surface, icon = DesignR.drawable.ic_ui_trash,
            )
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
