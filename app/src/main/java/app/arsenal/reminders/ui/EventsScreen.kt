package app.arsenal.reminders.ui

import app.arsenal.design.R as DesignR
import uk.akane.omni.R
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.arsenal.Screen
import app.arsenal.reminders.Event
import app.arsenal.reminders.edit
import app.arsenal.reminders.upcoming
import app.arsenal.store
import app.arsenal.ui.ArtIcon
import app.arsenal.ui.Arsenal
import app.arsenal.ui.IconChoice
import app.arsenal.ui.eventIcon
import app.arsenal.ui.eventIcons
import app.arsenal.ui.Chip
import app.arsenal.ui.DateButton
import app.arsenal.ui.Field
import app.arsenal.ui.InkButton
import app.arsenal.ui.InkDialog
import app.arsenal.ui.Label
import app.arsenal.ui.Page
import app.arsenal.ui.Panel
import app.arsenal.ui.Stamp
import app.arsenal.ui.TimeDialog
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.UUID

fun daysLeftText(days: Long?): String = when (days) {
    null -> "Passed"
    0L -> "Today"
    1L -> "1 day left"
    else -> "$days days left"
}

@Composable
fun EventsScreen(onOpen: (Screen) -> Unit) {
    val data by LocalContext.current.store.data.collectAsState()
    val now = rememberNow()

    Page("Events") {
        NotificationGate()
        InkButton(
            "Add event", { onOpen(Screen.EventEditor(null)) },
            Modifier.fillMaxWidth(), color = Arsenal.colors.yellow, icon = DesignR.drawable.ic_ui_add,
        )
        if (data.events.isEmpty()) {
            Panel(Modifier.fillMaxWidth()) {
                Text("No events yet.", style = MaterialTheme.typography.bodyLarge)
            }
        }
        upcoming(data, now.toLocalDate()).forEach { (event, days) ->
            Panel(Modifier.fillMaxWidth(), onClick = { onOpen(Screen.EventEditor(event.id)) }) {
                ArtIcon(eventIcon(event.icon))
                Label(
                    LocalDate.parse(event.date).format(DateTimeFormatter.ofPattern("d MMM yyyy")) +
                        if (event.yearly) " · yearly" else "",
                )
                Text(event.title, style = MaterialTheme.typography.titleLarge)
                Stamp(daysLeftText(days), if (days == 0L) Arsenal.colors.red else Arsenal.colors.sky)
            }
        }
    }
}

private val remindChoices = listOf(0 to "On the day", 1 to "1 day before", 7 to "7 days before")

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EventEditor(eventId: String?, onBack: () -> Unit) {
    val context = LocalContext.current
    val old = remember { context.store.data.value.events.firstOrNull { it.id == eventId } }

    var title by rememberSaveable { mutableStateOf(old?.title.orEmpty()) }
    var icon by rememberSaveable { mutableStateOf(old?.icon ?: "bell") }
    var date by rememberSaveable { mutableStateOf(old?.date ?: LocalDate.now().toString()) }
    var minute by rememberSaveable { mutableStateOf(old?.minute ?: 540) }
    var yearly by rememberSaveable { mutableStateOf(old?.yearly ?: false) }
    var remind by rememberSaveable { mutableStateOf((old?.remindDaysBefore ?: listOf(0)).joinToString(",")) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    var pickingTime by rememberSaveable { mutableStateOf(false) }
    var deleting by rememberSaveable { mutableStateOf(false) }
    fun chosen() = remind.split(',').mapNotNull { it.toIntOrNull() }

    fun save() {
        if (title.isBlank()) {
            error = "Give the event a title."
            return
        }
        val event = Event(old?.id ?: UUID.randomUUID().toString(), title.trim(), date, minute, yearly, chosen().sorted(), icon)
        edit(context) { data -> data.copy(events = data.events.filterNot { it.id == event.id } + event) }
        onBack()
    }

    Page(if (old == null) "Add event" else "Edit event") {
        Field(title, { title = it }, "Title")
        Label("Icon")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            eventIcons.forEach { choice ->
                IconChoice(choice.res, choice.label, icon == choice.key) { icon = choice.key }
            }
        }
        Label("Date")
        DateButton(LocalDate.parse(date), "Pick a date") { date = it.toString() }
        Label("Time")
        InkButton(timeText(context, minute), { pickingTime = true }, color = Arsenal.colors.surface, icon = DesignR.drawable.ic_ui_clock)
        Chip("Repeats yearly", yearly) { yearly = !yearly }
        Label("Remind me")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            remindChoices.forEach { (days, text) ->
                val on = days in chosen()
                Chip(text, on) { remind = (if (on) chosen() - days else chosen() + days).joinToString(",") }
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
        TimeDialog(onPick = { minute = it; pickingTime = false }, onDismiss = { pickingTime = false }, initial = minute)
    }
    if (deleting && old != null) {
        InkDialog(
            title = "Delete ${old.title}?",
            confirm = "Delete",
            confirmIcon = DesignR.drawable.ic_ui_trash,
            onConfirm = {
                deleting = false
                edit(context) { data -> data.copy(events = data.events.filterNot { it.id == old.id }) }
                onBack()
            },
            onDismiss = { deleting = false },
        ) { Text("This cannot be undone.", style = MaterialTheme.typography.bodyLarge) }
    }
}
