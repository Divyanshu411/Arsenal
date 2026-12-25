package app.arsenal.reminders.ui

import app.arsenal.design.R as DesignR
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.arsenal.Screen
import app.arsenal.reminders.Medicine
import app.arsenal.reminders.MedicineForm
import app.arsenal.reminders.Repeat
import app.arsenal.reminders.changedSchedule
import app.arsenal.reminders.edit
import app.arsenal.reminders.removeReminder
import app.arsenal.store
import app.arsenal.ui.ArtIcon
import app.arsenal.ui.Arsenal
import app.arsenal.ui.Chip
import app.arsenal.ui.DateButton
import app.arsenal.ui.Field
import app.arsenal.ui.InkButton
import app.arsenal.ui.Label
import app.arsenal.ui.Page
import app.arsenal.ui.Panel
import app.arsenal.ui.Stamp
import app.arsenal.ui.TimeDialog
import app.arsenal.ui.formIcon
import java.time.LocalDate
import java.time.LocalDateTime

private val weekdayNames = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")

private fun ints(text: String) = text.split(',').mapNotNull { it.toIntOrNull() }

/** When to take a stored medicine. Without [medicineId], it is picked from storage first. */
@Composable
fun ReminderEditor(medicineId: String?, onOpen: (Screen) -> Unit, onBack: () -> Unit) {
    val data by LocalContext.current.store.data.collectAsState()
    var picked by rememberSaveable { mutableStateOf(medicineId) }
    val medicine = data.medicines.firstOrNull { it.id == picked && !it.finished }
    BackHandler(enabled = medicineId == null && picked != null) { picked = null }

    if (medicine != null) {
        key(medicine.id) { ReminderForm(medicine, onBack) }
        return
    }
    Page("Add reminder") {
        val owned = data.medicines.filterNot { it.finished }.sortedBy { it.name.lowercase() }
        if (owned.isEmpty()) {
            Panel(Modifier.fillMaxWidth()) {
                Text("Nothing in storage yet.", style = MaterialTheme.typography.bodyLarge)
            }
        }
        owned.forEach { m ->
            Panel(Modifier.fillMaxWidth(), onClick = { picked = m.id }) {
                ArtIcon(formIcon(m.form))
                Text(m.name, style = MaterialTheme.typography.titleLarge)
                if (m.purpose.isNotBlank()) Text("For " + m.purpose, style = MaterialTheme.typography.bodyLarge)
                if (m.schedule != null) Stamp("Reminder set", Arsenal.colors.leaf)
            }
        }
        InkButton(
            "Add to storage", { onOpen(Screen.Editor(null)) },
            Modifier.fillMaxWidth(), color = Arsenal.colors.surface, icon = DesignR.drawable.ic_ui_add,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReminderForm(medicine: Medicine, onBack: () -> Unit) {
    val context = LocalContext.current
    val form = medicine.form
    val schedule = medicine.schedule
    val repeat = schedule?.repeat

    var perDose by rememberSaveable {
        // A spoonful rather than a single ml.
        val spoon = schedule == null && form == MedicineForm.LIQUID && medicine.perDose == 1
        mutableStateOf((if (spoon) 5 else medicine.perDose).toString())
    }
    var first by rememberSaveable {
        mutableStateOf(schedule?.let { it.anchor ?: it.since.take(10) } ?: LocalDate.now().toString())
    }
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

    fun save() {
        val rule = when (kind) {
            1 -> Repeat.Weekdays(ints(weekdays).toSet())
            2 -> Repeat.EveryDays(every.toIntOrNull() ?: 0)
            else -> Repeat.Daily
        }
        error = when {
            (perDose.toIntOrNull() ?: 0) < 1 -> "Amount per dose must be at least 1."
            ints(times).isEmpty() -> "Add at least one reminder time."
            rule is Repeat.Weekdays && rule.days.isEmpty() -> "Choose at least one weekday."
            rule is Repeat.EveryDays && rule.n < 1 -> "Days between doses must be at least 1."
            // A course that has already ended can still be edited; only a newly picked past day is refused.
            end != schedule?.end && end?.let { LocalDate.parse(it) < LocalDate.now() } == true ->
                "The last day is in the past, so no reminder would ring."
            else -> null
        }
        if (error != null) return
        val next = changedSchedule(
            schedule, ints(times), rule, end, LocalDateTime.now(),
            if (kind == 2) LocalDate.parse(first) else null,
        )
        edit(context) { data ->
            data.copy(
                medicines = data.medicines.map {
                    if (it.id == medicine.id) it.copy(perDose = perDose.toInt(), schedule = next) else it
                },
            )
        }
        onBack()
    }

    val unit = if (form == MedicineForm.LIQUID) form.many else form.many.replaceFirstChar(Char::uppercase)

    Page(if (schedule == null) "Add reminder" else "Edit reminder") {
        Panel(Modifier.fillMaxWidth()) {
            ArtIcon(formIcon(form))
            Text(medicine.name, style = MaterialTheme.typography.titleLarge)
        }
        Field(perDose, { perDose = it }, "$unit per dose", number = true)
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

        error?.let { Panel(Modifier.fillMaxWidth(), color = Arsenal.colors.red) { Text(it) } }
        InkButton("Save", ::save, Modifier.fillMaxWidth(), icon = DesignR.drawable.ic_ui_check)
        if (schedule != null) {
            InkButton(
                "Remove reminder",
                {
                    edit(context) { removeReminder(it, medicine.id) }
                    onBack()
                },
                Modifier.fillMaxWidth(), color = Arsenal.colors.surface, icon = DesignR.drawable.ic_ui_trash,
            )
        }
    }

    if (pickingTime) {
        TimeDialog(
            onPick = { times = (ints(times) + it).distinct().joinToString(","); pickingTime = false },
            onDismiss = { pickingTime = false },
        )
    }
}
