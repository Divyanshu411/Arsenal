package app.arsenal.ui

import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.layout.Row
import app.arsenal.design.R
import android.text.format.DateFormat
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.res.painterResource
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import androidx.compose.foundation.background
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.material3.Icon
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private fun Modifier.hardShadow(color: Color, offset: Dp) = drawBehind {
    val o = offset.toPx()
    drawRoundRect(color, Offset(o, o), size, CornerRadius(4.dp.toPx()))
}

/** Paper background with the dot grain. */
@Composable
fun Modifier.paper(paper: Color = Arsenal.colors.paper): Modifier {
    val dot = Arsenal.colors.ink.copy(alpha = 0.08f)
    return background(paper).drawWithCache {
        val step = 8.dp.toPx()
        val area = size
        val dots = buildList {
            var y = step / 2
            while (y < area.height) {
                var x = step / 2
                while (x < area.width) {
                    add(Offset(x, y))
                    x += step
                }
                y += step
            }
        }
        onDrawBehind {
            drawPoints(dots, PointMode.Points, dot, strokeWidth = 1.5.dp.toPx(), cap = StrokeCap.Round)
        }
    }
}

/** A whole screen: paper, system bar padding and vertical scrolling. */
@Composable
fun Page(
    title: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        Modifier
            .fillMaxSize()
            .paper()
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(Arsenal.gap),
    ) {
        if (title != null) SectionHeading(title)
        content()
    }
}

@Composable
fun Panel(
    modifier: Modifier = Modifier,
    color: Color = Arsenal.colors.surface,
    onClick: (() -> Unit)? = null,
    /** For modifiers that must see touches before the click does. */
    inner: Modifier = Modifier,
    padding: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = Arsenal.colors
    Column(
        modifier
            .padding(end = Arsenal.shadow, bottom = Arsenal.shadow)
            .hardShadow(colors.shadow, Arsenal.shadow)
            .background(color, Arsenal.shape)
            .border(Arsenal.border, colors.line, Arsenal.shape)
            .clip(Arsenal.shape)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .then(inner)
            .padding(padding),
        verticalArrangement = Arrangement.spacedBy(Arsenal.tight),
    ) { OnFill(color) { content() } }
}

/**
 * Outlined button that moves into its shadow while pressed. The [icon] sits before the words, or
 * above them when [stacked], for buttons that share a narrow row.
 */
@Composable
fun InkButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = Arsenal.colors.red,
    @DrawableRes icon: Int? = null,
    stacked: Boolean = false,
    enabled: Boolean = true,
    vector: ImageVector? = null,
) {
    val colors = Arsenal.colors
    val ink = colors.on(color)
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val focused by source.collectIsFocusedAsState()
    // A button that cannot be used lies flat and faded.
    val shift = if (pressed || !enabled) Arsenal.shadow else 0.dp
    val picture = @Composable {
        if (icon != null) Icon(painterResource(icon), contentDescription = null, Modifier.size(20.dp), tint = ink)
        if (vector != null) Icon(vector, contentDescription = null, Modifier.size(20.dp), tint = ink)
    }
    val words = @Composable {
        Text(text.uppercase(), style = MaterialTheme.typography.labelLarge, color = ink, textAlign = TextAlign.Center)
    }
    Box(modifier.padding(end = Arsenal.shadow, bottom = Arsenal.shadow), propagateMinConstraints = true) {
        Box(
            Modifier
                .offset(shift, shift)
                .hardShadow(colors.shadow, Arsenal.shadow - shift)
                .background(color, Arsenal.shape)
                .border(if (focused) Arsenal.shadow else Arsenal.border, colors.line, Arsenal.shape)
                .clickable(source, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
                .alpha(if (enabled) 1f else 0.4f)
                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                .padding(horizontal = if (stacked) 4.dp else 16.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (stacked) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    picture()
                    words()
                }
            } else {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(Arsenal.tight),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    picture()
                    words()
                }
            }
        }
    }
}

/** A square [InkButton] that is only an icon; [description] says what it does. */
@Composable
fun InkIconButton(
    vector: ImageVector,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = Arsenal.colors.surface,
    enabled: Boolean = true,
) {
    val colors = Arsenal.colors
    val ink = colors.on(color)
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val shift = if (pressed || !enabled) Arsenal.shadow else 0.dp
    Box(modifier.padding(end = Arsenal.shadow, bottom = Arsenal.shadow)) {
        Box(
            Modifier
                .offset(shift, shift)
                .hardShadow(colors.shadow, Arsenal.shadow - shift)
                .background(color, Arsenal.shape)
                .border(Arsenal.border, colors.line, Arsenal.shape)
                .clickable(source, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
                .size(48.dp),
            contentAlignment = Alignment.Center,
        ) {
            Icon(vector, description, Modifier.size(24.dp), tint = if (enabled) ink else ink.copy(alpha = 0.4f))
        }
    }
}

@Composable
fun Stamp(text: String, color: Color) {
    Text(
        text.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        color = Arsenal.colors.on(color),
        modifier = Modifier
            .rotate(-2f)
            .background(color, Arsenal.shape)
            .border(Arsenal.thinBorder, Arsenal.colors.line, Arsenal.shape)
            .padding(horizontal = 8.dp, vertical = 4.dp),
    )
}

/** Small uppercase mono label. */
@Composable
fun Label(text: String, modifier: Modifier = Modifier) {
    Text(text.uppercase(), modifier, style = MaterialTheme.typography.labelSmall, color = Arsenal.colors.ink)
}

@Composable
fun SectionHeading(text: String) {
    Column(Modifier.fillMaxWidth()) {
        Text(text, style = MaterialTheme.typography.headlineSmall, color = Arsenal.colors.ink)
        HorizontalDivider(Modifier.padding(top = 8.dp), thickness = 2.dp, color = Arsenal.colors.ink)
    }
}

@Composable
fun Field(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier.fillMaxWidth(),
    number: Boolean = false,
    link: Boolean = false,
) {
    OutlinedTextField(
        value = value,
        onValueChange = { onValueChange(if (number) it.filter(Char::isDigit).take(6) else it) },
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = if (number) {
            KeyboardOptions(keyboardType = KeyboardType.Number)
        } else if (link) {
            KeyboardOptions(keyboardType = KeyboardType.Uri)
        } else {
            KeyboardOptions(capitalization = KeyboardCapitalization.Sentences)
        },
        shape = Arsenal.shape,
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = Arsenal.colors.surface,
            unfocusedContainerColor = Arsenal.colors.surface,
            unfocusedBorderColor = Arsenal.colors.line,
            focusedBorderColor = Arsenal.colors.line,
        ),
        modifier = modifier.padding(end = Arsenal.shadow).layout { measurable, constraints ->
            // Material keeps room above the box for the floating label; the gap between fields
            // already holds it, so the box sits as close to what is above as anything else does.
            val field = measurable.measure(constraints)
            val above = 8.dp.roundToPx()
            layout(field.width, field.height - above) { field.place(0, -above) }
        },
    )
}

/** A choice that can be on or off; on is filled yellow and outlined heavier. */
@Composable
fun Chip(text: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val colors = Arsenal.colors
    val fill = if (selected) colors.yellow else colors.surface
    val ink = colors.on(fill)
    Box(
        modifier
            .background(fill, Arsenal.shape)
            .border(if (selected) Arsenal.border else Arsenal.thinBorder, colors.line, Arsenal.shape)
            .clip(Arsenal.shape)
            .toggleable(selected, role = Role.Checkbox, onValueChange = { onClick() })
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = MaterialTheme.typography.labelMedium, color = ink)
    }
}

/** A dialog in the panel style with a confirm and a cancel button. */
@Composable
fun InkDialog(
    title: String,
    confirm: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    confirmIcon: Int = R.drawable.ic_ui_check,
    dismiss: String = "Cancel",
    content: @Composable () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.border(Arsenal.border, Arsenal.colors.line, Arsenal.shape),
        shape = Arsenal.shape,
        containerColor = Arsenal.colors.surface,
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = content,
        confirmButton = { InkButton(confirm, onConfirm, icon = confirmIcon) },
        dismissButton = { InkButton(dismiss, onDismiss, color = Arsenal.colors.surface, icon = R.drawable.ic_ui_close) },
    )
}

/** Shows the chosen date and opens a calendar to change it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateButton(date: LocalDate?, empty: String, onPick: (LocalDate) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    InkButton(
        date?.format(DateTimeFormatter.ofPattern("EEE, d MMM yyyy")) ?: empty,
        { open = true },
        color = Arsenal.colors.surface,
        icon = R.drawable.ic_ui_calendar,
    )
    if (open) {
        // The picker counts in UTC days.
        val state = rememberDatePickerState((date ?: LocalDate.now()).toEpochDay() * DAY_MILLIS)
        DatePickerDialog(
            onDismissRequest = { open = false },
            modifier = Modifier.border(Arsenal.border, Arsenal.colors.line, Arsenal.shape),
            shape = Arsenal.shape,
            confirmButton = {
                InkButton("OK", {
                    state.selectedDateMillis?.let { onPick(LocalDate.ofEpochDay(it / DAY_MILLIS)) }
                    open = false
                }, icon = R.drawable.ic_ui_check)
            },
            dismissButton = {
                InkButton("Cancel", { open = false }, color = Arsenal.colors.surface, icon = R.drawable.ic_ui_close)
            },
        ) { DatePicker(state) }
    }
}

private const val DAY_MILLIS = 86_400_000L

/** A clock; [onPick] gets the minute of the day. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimeDialog(onPick: (Int) -> Unit, onDismiss: () -> Unit, initial: Int = 540) {
    val state = rememberTimePickerState(
        initial / 60, initial % 60, DateFormat.is24HourFormat(LocalContext.current),
    )
    InkDialog("Pick a time", "OK", { onPick(state.hour * 60 + state.minute) }, onDismiss) {
        Column(Modifier.verticalScroll(rememberScrollState())) { TimePicker(state) }
    }
}

/** A drawn icon beside its words; the words carry the meaning. */
@Composable
fun ArtIcon(@DrawableRes res: Int, size: Dp = 48.dp, greyed: Boolean = false) {
    Image(
        painterResource(res),
        contentDescription = null,
        Modifier.size(size),
        alpha = if (greyed) 0.55f else 1f,
        colorFilter = if (greyed) ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) }) else null,
    )
}

/** One of a set of pictures, filled yellow and outlined heavier when chosen. */
@Composable
fun IconChoice(@DrawableRes res: Int, label: String, selected: Boolean, onClick: () -> Unit) {
    val colors = Arsenal.colors
    val fill = if (selected) colors.yellow else colors.surface
    val ink = colors.on(fill)
    Column(
        Modifier
            .width(88.dp)
            .background(fill, Arsenal.shape)
            .border(if (selected) Arsenal.border else Arsenal.thinBorder, colors.line, Arsenal.shape)
            .clip(Arsenal.shape)
            .selectable(selected, role = Role.RadioButton, onClick = onClick)
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        ArtIcon(res, 40.dp)
        Text(label, style = MaterialTheme.typography.labelSmall, color = ink)
    }
}
