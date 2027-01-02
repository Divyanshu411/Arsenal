package app.arsenal.wheel

import android.text.format.DateFormat
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import app.arsenal.design.R as DesignR
import androidx.compose.ui.res.painterResource
import androidx.compose.material3.Icon
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import app.arsenal.store
import app.arsenal.ui.Arsenal
import app.arsenal.ui.Chip
import app.arsenal.ui.Field
import app.arsenal.ui.InkButton
import app.arsenal.ui.InkDialog
import app.arsenal.ui.Label
import app.arsenal.ui.OnFill
import app.arsenal.ui.Panel
import app.arsenal.ui.paper
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.UUID
import kotlin.math.roundToInt
import kotlin.random.Random

private enum class Sheet { NONE, OPTIONS, SETTINGS, WHEELS, STATS }

/** The wheel on a manga page; the page takes the colour it lands on. */
@Composable
fun WheelScreen() {
    val context = LocalContext.current
    val data by context.store.data.collectAsState()
    val colors = Arsenal.colors
    val type = MaterialTheme.typography
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val tickSound = rememberTickSound()

    var chosen by rememberSaveable { mutableStateOf<String?>(null) }
    val wheel = data.wheels.firstOrNull { it.id == chosen } ?: data.wheels.firstOrNull()
    val options = wheel?.options.orEmpty()
    val resultSounds = rememberResultSounds(options.indices.map { wheel!!.soundFor(it) }.toSet())
    // Kept between frames: a new list would draw the whole wheel again while it turns.
    val slices = remember(wheel) { wheel?.slices().orEmpty() }
    val ready = options.size >= MIN_OPTIONS
    val fillOf = { option: Int -> wheelPalette[wheel!!.colorIndex(option).mod(wheelPalette.size)].second }

    var resting by rememberSaveable { mutableFloatStateOf(0f) }
    val rotation = remember { Animatable(resting) }
    var spinning by remember { mutableStateOf(false) }
    // The last pick belongs to the wheel and slices it was made on.
    var winner by rememberSaveable(wheel?.id, options, slices.size) { mutableStateOf<Int?>(null) }
    var sheet by rememberSaveable { mutableStateOf(Sheet.NONE) }
    val page by animateColorAsState(winner?.let(fillOf) ?: colors.paper, tween(500), label = "page")

    // New or changed slices: settle on the middle of one, not on the line between two.
    LaunchedEffect(wheel?.id, options, slices.size) {
        if (ready && !spinning && winner == null) {
            resting = targetRotation(rotation.value, indexAt(rotation.value, slices.size), slices.size, 0, 0f).mod(360f)
            rotation.snapTo(resting)
        }
    }

    // The option under the pointer, read out above the wheel.
    val under by remember(slices) {
        derivedStateOf { if (slices.size >= MIN_OPTIONS) slices[indexAt(rotation.value, slices.size)] else -1 }
    }
    // A tick as each slice passes, watched here without composing the screen again.
    LaunchedEffect(slices) {
        if (slices.size < MIN_OPTIONS) return@LaunchedEffect
        snapshotFlow { indexAt(rotation.value, slices.size) }.drop(1).collect {
            if (spinning && tickSound.play()) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    fun spin() {
        if (spinning || !ready || wheel == null) return
        spinning = true
        winner = null
        val index = pickIndex(slices.size)
        val target = targetRotation(rotation.value, index, slices.size, wheel.turns(), Random.nextFloat() * 0.9f - 0.45f)
        scope.launch {
            rotation.animateTo(target, tween(wheel.spinMillis(), easing = Easing { spinProgress(it) }))
            resting = target.mod(360f)
            rotation.snapTo(resting)
            winner = slices[index]
            resultSounds.play(wheel.soundFor(slices[index]))
            val now = System.currentTimeMillis()
            context.store.update { data -> data.copy(wheels = data.wheels.map { if (it.id == wheel.id) it.spun(now) else it }) }
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            spinning = false
        }
    }

    val names = remember(wheel) { slices.map { options[it] } }
    val fills = remember(wheel) { slices.map(fillOf) }

    Column(
        Modifier.fillMaxSize().paper(page).safeDrawingPadding().padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Arsenal.gap),
    ) {
        // The page takes the winning colour, so the heading has to read on it.
        OnFill(page) {
            Column(Modifier.fillMaxWidth()) {
                // The wheel's name, with the way to another one beside it.
                Row(
                    Modifier.fillMaxWidth().padding(bottom = Arsenal.tight),
                    horizontalArrangement = Arrangement.spacedBy(Arsenal.tight),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        (wheel?.name ?: "Spin the wheel") + if (winner != null) " · picked ✦" else "",
                        Modifier.weight(1f),
                        style = type.titleLarge,
                        color = Arsenal.colors.ink,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    InkButton(
                        "Wheels", { if (!spinning) sheet = Sheet.WHEELS },
                        color = colors.surface, icon = DesignR.drawable.ic_ui_wheel,
                    )
                }
                Text(
                    if (under >= 0) options[under] else if (ready) "Who decides?" else "Add options",
                    style = type.displayMedium,
                    color = Arsenal.colors.ink,
                    // The pick is named only here, so it gets room to be read in full.
                    maxLines = if (winner != null) 2 else 1,
                    overflow = TextOverflow.Ellipsis,
                )
                HorizontalDivider(Modifier.padding(top = 6.dp), thickness = 3.dp, color = Arsenal.colors.ink)
            }
        }

        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            WheelDial(
                names = names,
                fills = fills,
                textSize = wheel?.textSize ?: 3,
                rotation = { rotation.value },
                modifier = Modifier
                    .size(min(maxWidth, maxHeight - POINTER_HANG * 2))
                    // The wheel is the spin button; an empty one opens the options.
                    .clickable(
                        enabled = !spinning,
                        onClickLabel = if (ready) "Spin" else "Add options",
                        role = Role.Button,
                        indication = null,
                        interactionSource = null,
                    ) { if (ready) spin() else sheet = Sheet.OPTIONS }
                    .semantics { contentDescription = "Wheel" },
            )
        }

        if (context.store.damaged) {
            Panel(Modifier.fillMaxWidth(), color = colors.red) {
                Text("The data file cannot be read, so wheels are not saved.", style = type.bodyMedium, color = colors.ink)
            }
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Arsenal.tight)) {
            listOf(
                Triple("Options", Sheet.OPTIONS, DesignR.drawable.ic_ui_list),
                Triple("Settings", Sheet.SETTINGS, DesignR.drawable.ic_ui_sliders),
                Triple("Stats", Sheet.STATS, DesignR.drawable.ic_ui_stats),
            ).forEach { (name, to, icon) ->
                InkButton(
                    name, { if (!spinning) sheet = to }, Modifier.weight(1f),
                    color = colors.surface, icon = icon, stacked = true,
                )
            }
        }
    }

    fun change(next: (List<Wheel>) -> List<Wheel>) {
        context.store.update { it.copy(wheels = next(it.wheels)) }
    }

    /** Saves the shown wheel after [next], making the first one if there is none. */
    fun edit(next: (Wheel) -> Wheel) {
        val id = wheel?.id ?: UUID.randomUUID().toString()
        chosen = id
        change { all ->
            if (all.any { it.id == id }) {
                all.map { if (it.id == id) next(it) else it }
            } else {
                all + next(Wheel(id, "My wheel", emptyList()))
            }
        }
    }

    when (sheet) {
        Sheet.OPTIONS -> PaperSheet({ sheet = Sheet.NONE }) { OptionsSheet(wheel, ::edit, resultSounds::play) }
        Sheet.SETTINGS -> PaperSheet({ sheet = Sheet.NONE }) { SettingsSheet(wheel, ::edit, resultSounds::play) }
        Sheet.WHEELS -> PaperSheet({ sheet = Sheet.NONE }) {
            WheelsSheet(
                data.wheels,
                wheel,
                onPick = { chosen = it; sheet = Sheet.NONE },
                onNew = { name ->
                    val new = Wheel(UUID.randomUUID().toString(), name, emptyList())
                    change { it + new }
                    chosen = new.id
                    sheet = Sheet.OPTIONS
                },
                onRename = { id, name -> change { all -> all.map { if (it.id == id) it.copy(name = name) else it } } },
                onDelete = { id -> change { all -> all.filterNot { it.id == id } } },
            )
        }
        Sheet.STATS -> PaperSheet({ sheet = Sheet.NONE }) { StatsSheet(data.wheels) }
        Sheet.NONE -> Unit
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PaperSheet(onDismiss: () -> Unit, content: @Composable () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Arsenal.colors.paper,
        shape = Arsenal.shape,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .imePadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(Arsenal.gap),
        ) { content() }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OptionsSheet(wheel: Wheel?, onEdit: ((Wheel) -> Wheel) -> Unit, onHear: (WheelSound) -> Unit) {
    val options = wheel?.options.orEmpty()
    val type = MaterialTheme.typography
    val ink = Arsenal.colors.ink
    var typed by rememberSaveable { mutableStateOf("") }
    // The option whose colours are open.
    var painting by rememberSaveable { mutableStateOf(-1) }
    // The option whose sounds are open.
    var tuning by rememberSaveable { mutableStateOf(-1) }
    fun add() {
        val option = typed.trim()
        if (option.isEmpty() || options.size >= MAX_OPTIONS) return
        onEdit { it.withOption(option) }
        typed = ""
    }

    Label("The options · ${options.size} of $MAX_OPTIONS")
    if (wheel != null) options.forEachIndexed { i, option ->
        key(i) {
            val color = wheel.colorIndex(i).mod(wheelPalette.size)
            Column(
                Modifier
                    .fillMaxWidth()
                    .background(Arsenal.colors.surface, Arsenal.shape)
                    .border(Arsenal.thinBorder, ink, Arsenal.shape),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Swatch(color, "Colour of $option: ${wheelPalette[color].first}", false) {
                        painting = if (painting == i) -1 else i
                        tuning = -1
                    }
                    Text(option, Modifier.weight(1f), style = type.bodyLarge)
                    Chip(wheel.soundFor(i).label, tuning == i) {
                        tuning = if (tuning == i) -1 else i
                        painting = -1
                    }
                    Box(
                        Modifier
                            .size(48.dp)
                            .clickable(role = Role.Button) { painting = -1; tuning = -1; onEdit { it.without(i) } }
                            .semantics { contentDescription = "Remove $option" },
                        contentAlignment = Alignment.Center,
                    ) { Icon(painterResource(DesignR.drawable.ic_ui_close), contentDescription = null, Modifier.size(20.dp), tint = ink) }
                }
                if (painting == i) {
                    FlowRow {
                        wheelPalette.forEachIndexed { c, (name, _) ->
                            Swatch(c, name, c == color) { painting = -1; onEdit { it.recolored(i, c) } }
                        }
                    }
                }
                // Picking one plays it.
                if (tuning == i) {
                    FlowRow(Modifier.padding(Arsenal.tight), horizontalArrangement = Arrangement.spacedBy(Arsenal.tight)) {
                        WheelSound.entries.forEach { sound ->
                            Chip(sound.label, sound == wheel.soundFor(i)) {
                                tuning = -1
                                onEdit { it.withSound(i, sound) }
                                onHear(sound)
                            }
                        }
                    }
                }
            }
        }
    }
    if (options.size < MAX_OPTIONS) {
        OutlinedTextField(
            value = typed,
            onValueChange = { typed = it },
            label = { Text("New option") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
            // Done adds and keeps the keyboard up for the next one.
            keyboardActions = KeyboardActions(onDone = { add() }),
            shape = Arsenal.shape,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = Arsenal.colors.surface,
                unfocusedContainerColor = Arsenal.colors.surface,
                unfocusedBorderColor = ink,
                focusedBorderColor = ink,
            ),
            modifier = Modifier.fillMaxWidth(),
        )
        InkButton("Add option", ::add, icon = DesignR.drawable.ic_ui_add)
    }
}

@Composable
private fun Swatch(color: Int, label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .size(48.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label }
            .padding(9.dp)
            .background(wheelPalette[color].second, Arsenal.shape)
            .border(if (selected) Arsenal.border else Arsenal.thinBorder, Arsenal.colors.ink, Arsenal.shape),
        contentAlignment = Alignment.Center,
    ) { if (selected) Text("✓", style = MaterialTheme.typography.titleSmall) }
}

@Composable
@OptIn(ExperimentalLayoutApi::class)
private fun SettingsSheet(wheel: Wheel?, onEdit: ((Wheel) -> Wheel) -> Unit, onHear: (WheelSound) -> Unit) {
    val options = wheel?.options.orEmpty()
    Label("Spin settings")
    Panel(Modifier.fillMaxWidth()) {
        Label("Result sound")
        // Picking one plays it.
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Arsenal.tight)) {
            WheelSound.entries.forEach { sound ->
                Chip(sound.label, sound == (wheel?.sound ?: WheelSound.TADA)) {
                    onEdit { it.copy(sound = sound) }
                    onHear(sound)
                }
            }
        }
    }
    if (options.size >= MIN_OPTIONS) {
        val now = (wheel?.repeats ?: MAX_REPEATS).coerceIn(1, MAX_REPEATS)
        Setting("Repeat slices", now, 1..MAX_REPEATS, { "× $it · ${options.size * it} slices" }) { v -> onEdit { it.copy(repeats = v) } }
    }
    val size = wheel?.textSize ?: 3
    Setting("Text size", size, 1..7, { "${(wheelTextScale(it) * 100).roundToInt()}%" }) { v -> onEdit { it.copy(textSize = v) } }
    val length = SpinLength.of(wheel?.seconds ?: DEFAULT_SECONDS).ordinal
    Setting("Spin length", length, SpinLength.entries.indices, { SpinLength.entries[it].label }) { v ->
        onEdit { it.copy(seconds = SpinLength.entries[v].seconds) }
    }
    Setting("Speed", wheel?.speed ?: DEFAULT_SPEED, 1..5, { listOf("Lazy", "Easy", "Lively", "Fast", "Wild")[it - 1] }) { v ->
        onEdit { it.copy(speed = v) }
    }
}

@Composable
private fun StatsSheet(wheels: List<Wheel>) {
    val context = LocalContext.current
    val ink = Arsenal.colors.ink
    val type = MaterialTheme.typography
    val format = DateTimeFormatter.ofPattern(
        if (DateFormat.is24HourFormat(context)) "d MMM yyyy, HH:mm" else "d MMM yyyy, h:mm a",
    )
    fun say(at: Long?) = at?.let { Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).format(format) } ?: "Never"
    fun count(spins: Int) = if (spins == 1) "1 spin" else "$spins spins"

    Label("Spin stats")
    Panel(Modifier.fillMaxWidth(), color = Arsenal.colors.yellow) {
        OnFill(Arsenal.colors.yellow) {
            Text(count(wheels.sumOf { it.spins }), style = type.displayMedium, color = Arsenal.colors.ink)
            Label("Last used · ${say(wheels.mapNotNull { it.lastSpun }.maxOrNull())}")
        }
    }
    // The wheel used most recently comes first.
    wheels.sortedByDescending { it.lastSpun ?: 0L }.forEach {
        Panel(Modifier.fillMaxWidth()) {
            Text(it.name, style = type.titleLarge, color = ink)
            Text("${count(it.spins)} · Last used: ${say(it.lastSpun)}", style = type.bodyMedium, color = ink)
        }
    }
}

/** A labelled slider over whole numbers, saved when the finger lifts. */
@Composable
private fun Setting(name: String, value: Int, range: IntRange, say: (Int) -> String, onSet: (Int) -> Unit) {
    var held by remember(value) { mutableFloatStateOf(value.toFloat()) }
    val ink = Arsenal.colors.ink
    Panel(Modifier.fillMaxWidth()) {
        Label(name)
        Text(say(held.roundToInt().coerceIn(range)), style = MaterialTheme.typography.titleLarge, color = ink)
        Slider(
            value = held,
            onValueChange = { held = it },
            onValueChangeFinished = { onSet(held.roundToInt().coerceIn(range)) },
            valueRange = range.first.toFloat()..range.last.toFloat(),
            steps = (range.last - range.first - 1).coerceAtLeast(0),
            colors = SliderDefaults.colors(
                thumbColor = ink,
                activeTrackColor = ink,
                inactiveTrackColor = Arsenal.colors.yellow,
                activeTickColor = Arsenal.colors.yellow,
                inactiveTickColor = ink,
            ),
            modifier = Modifier.semantics { contentDescription = name },
        )
    }
}

/** One saved wheel: its picture over its name. */
@Composable
private fun WheelTile(wheel: Wheel, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val colors = Arsenal.colors
    val fill = if (selected) colors.yellow else colors.surface
    Column(
        modifier
            .background(fill, Arsenal.shape)
            .border(if (selected) Arsenal.border else Arsenal.thinBorder, colors.line, Arsenal.shape)
            .clip(Arsenal.shape)
            .selectable(selected, role = Role.RadioButton, onClick = onClick)
            .padding(Arsenal.tight),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Arsenal.tight),
    ) {
        WheelPicture(wheel, Modifier.fillMaxWidth().aspectRatio(1f))
        Text(
            wheel.name,
            style = MaterialTheme.typography.titleSmall,
            color = colors.on(fill),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WheelsSheet(
    wheels: List<Wheel>,
    current: Wheel?,
    onPick: (String) -> Unit,
    onNew: (String) -> Unit,
    onRename: (String, String) -> Unit,
    onDelete: (String) -> Unit,
) {
    // "new", "rename", "delete" or nothing.
    var dialog by rememberSaveable { mutableStateOf("") }
    var name by rememberSaveable { mutableStateOf("") }

    Label("Saved wheels")
    if (wheels.isEmpty()) Text("No wheels yet.", style = MaterialTheme.typography.bodyLarge)
    wheels.chunked(2).forEach { pair ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Arsenal.gap)) {
            pair.forEach { WheelTile(it, it.id == current?.id, Modifier.weight(1f)) { onPick(it.id) } }
            if (pair.size == 1) Spacer(Modifier.weight(1f))
        }
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        InkButton("New", { name = ""; dialog = "new" }, icon = DesignR.drawable.ic_ui_add)
        if (current != null) {
            InkButton("Rename", { name = current.name; dialog = "rename" }, color = Arsenal.colors.surface, icon = DesignR.drawable.ic_ui_edit)
            InkButton("Delete", { dialog = "delete" }, color = Arsenal.colors.surface, icon = DesignR.drawable.ic_ui_trash)
        }
    }

    when (dialog) {
        "new", "rename" -> InkDialog(
            title = if (dialog == "new") "New wheel" else "Rename wheel",
            confirm = "Save",
            onConfirm = {
                val typed = name.trim()
                if (typed.isNotEmpty()) {
                    if (dialog == "new") onNew(typed) else current?.let { onRename(it.id, typed) }
                    dialog = ""
                }
            },
            onDismiss = { dialog = "" },
        ) { Field(name, { name = it }, "Name") }

        "delete" -> current?.let {
            InkDialog(
                title = "Delete ${it.name}?",
                confirm = "Delete",
                confirmIcon = DesignR.drawable.ic_ui_trash,
                onConfirm = { onDelete(it.id); dialog = "" },
                onDismiss = { dialog = "" },
            ) { Text("Its options go with it.", style = MaterialTheme.typography.bodyLarge) }
        }
    }
}
