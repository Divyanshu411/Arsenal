package app.arsenal.reminders.ui

import app.arsenal.design.R as DesignR
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import app.arsenal.reminders.AppData
import app.arsenal.reminders.DayMark
import app.arsenal.reminders.dayDoses
import app.arsenal.reminders.dayMark
import app.arsenal.ui.Arsenal
import app.arsenal.ui.InkButton
import app.arsenal.ui.InkIconButton
import app.arsenal.ui.Label
import app.arsenal.ui.Panel
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter

/** A month at a time: what was taken and missed, and what is still to come. */
@Composable
fun CalendarTab(data: AppData) {
    val context = LocalContext.current
    val now = rememberNow()
    val today = now.toLocalDate()
    var chosen by rememberSaveable { mutableStateOf(today.toString()) }
    var shown by rememberSaveable { mutableStateOf(YearMonth.from(today).toString()) }
    val date = LocalDate.parse(chosen)
    val month = YearMonth.parse(shown)
    val marks = remember(data, month, now) {
        (1..month.lengthOfMonth()).map { day ->
            dayMark(dayDoses(data, month.atDay(day), now).map { it.second })
        }
    }
    // Turning the page keeps a day of that month chosen.
    fun show(next: YearMonth) {
        shown = next.toString()
        chosen = if (next == YearMonth.from(today)) today.toString() else next.atDay(1).toString()
    }

    Panel(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            InkIconButton(ImageVector.vectorResource(DesignR.drawable.ic_ui_prev), "Previous month", { show(month.minusMonths(1)) })
            Text(month.format(DateTimeFormatter.ofPattern("MMMM yyyy")), style = MaterialTheme.typography.titleLarge)
            InkIconButton(ImageVector.vectorResource(DesignR.drawable.ic_ui_next), "Next month", { show(month.plusMonths(1)) })
        }
        Row(Modifier.fillMaxWidth()) {
            listOf("Mo", "Tu", "We", "Th", "Fr", "Sa", "Su").forEach {
                Text(it, Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center)
            }
        }
        val blanks = month.atDay(1).dayOfWeek.value - 1
        val cells = List(blanks) { 0 } + (1..month.lengthOfMonth()).toList()
        cells.chunked(7).forEach { week ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                week.forEach { day ->
                    if (day == 0) {
                        Spacer(Modifier.weight(1f))
                    } else {
                        val cell = month.atDay(day)
                        DayCell(cell, marks[day - 1], cell == date, cell == today, Modifier.weight(1f)) {
                            chosen = cell.toString()
                        }
                    }
                }
                repeat(7 - week.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
    if (month != YearMonth.from(today) || date != today) {
        InkButton(
            "Today", { show(YearMonth.from(today)) },
            Modifier.fillMaxWidth(), color = Arsenal.colors.surface, icon = DesignR.drawable.ic_ui_calendar,
        )
    }

    Label(date.format(DateTimeFormatter.ofPattern("EEEE · d MMMM yyyy")))
    val doses = dayDoses(data, date, now)
    if (doses.isEmpty()) {
        Panel(Modifier.fillMaxWidth()) {
            Text("No doses on this day.", style = MaterialTheme.typography.bodyLarge)
        }
    }
    doses.forEach { (dose, state) ->
        DosePanel(data, dose, state, timeText(context, dose.due.toLocalTime()), markable = date <= today)
    }
}

@Composable
private fun DayCell(
    date: LocalDate,
    mark: DayMark,
    selected: Boolean,
    today: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val colors = Arsenal.colors
    // The sign under the number says the same as the colour.
    val (fill, sign, says) = when (mark) {
        DayMark.NONE -> Triple(Color.Transparent, " ", "no doses")
        DayMark.TAKEN -> Triple(colors.leaf, "✓", "all taken")
        DayMark.MISSED -> Triple(colors.red, "!", "missed")
        DayMark.SCHEDULED -> Triple(colors.sky, "•", "scheduled")
        DayMark.SKIPPED -> Triple(colors.paper, "–", "skipped")
    }
    val spoken = date.format(DateTimeFormatter.ofPattern("d MMMM")) + ", " + says
    Column(
        modifier
            .background(fill, Arsenal.shape)
            .border(
                if (selected) Arsenal.border else Arsenal.thinBorder,
                if (selected) colors.line else colors.line.copy(alpha = 0.15f),
                Arsenal.shape,
            )
            .selectable(selected, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = spoken }
            .heightIn(min = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            date.dayOfMonth.toString(),
            style = if (today) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium,
            textDecoration = if (today) TextDecoration.Underline else null,
            color = colors.on(fill),
        )
        Text(sign, style = MaterialTheme.typography.labelSmall, color = colors.on(fill))
    }
}
