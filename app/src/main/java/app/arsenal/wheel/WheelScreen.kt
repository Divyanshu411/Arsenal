package app.arsenal.wheel

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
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
import app.arsenal.ui.Panel
import app.arsenal.ui.paper
import kotlinx.coroutines.launch
import uk.akane.omni.R
import java.util.UUID
import kotlin.random.Random

private const val SPIN_MILLIS = 4000
private const val DIAL_WIDTH = 1.12f

private enum class Sheet { NONE, OPTIONS, WHEELS }

/**
 * Laid out like the compass: the reading on top, a pointer, a dial wider than the screen, and a
 * square button in each bottom corner.
 */
@Composable
fun WheelScreen() {
    val context = LocalContext.current
    val data by context.store.data.collectAsState()
    val colors = Arsenal.colors
    val type = MaterialTheme.typography
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    var chosen by rememberSaveable { mutableStateOf<String?>(null) }
    val wheel = data.wheels.firstOrNull { it.id == chosen } ?: data.wheels.firstOrNull()
    val options = wheel?.options.orEmpty()
    val ready = options.size >= MIN_OPTIONS

    var resting by rememberSaveable { mutableFloatStateOf(0f) }
    val rotation = remember { Animatable(resting) }
    var spinning by remember { mutableStateOf(false) }
    // The last pick belongs to the wheel and options it was made on.
    var picked by rememberSaveable(wheel?.id, options) { mutableStateOf<String?>(null) }
    var winner by rememberSaveable(wheel?.id, options) { mutableStateOf<Int?>(null) }
    var sheet by rememberSaveable { mutableStateOf(Sheet.NONE) }

    // New or changed options: settle on the middle of a slice, not on the line between two.
    LaunchedEffect(wheel?.id, options) {
        if (ready && !spinning && picked == null) {
            resting = targetRotation(rotation.value, indexAt(rotation.value, options.size), options.size, 0, 0f).mod(360f)
            rotation.snapTo(resting)
        }
    }

    // What sits under the pointer, read the way the compass reads its heading.
    val under by remember(options) {
        derivedStateOf { if (options.size >= MIN_OPTIONS) indexAt(rotation.value, options.size) else -1 }
    }
    LaunchedEffect(under) {
        if (spinning) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }

    fun spin() {
        if (spinning || !ready) return
        spinning = true
        picked = null
        winner = null
        val index = pickIndex(options.size)
        val target = targetRotation(rotation.value, index, options.size, 5, Random.nextFloat() * 0.9f - 0.45f)
        scope.launch {
            rotation.animateTo(target, tween(SPIN_MILLIS, easing = CubicBezierEasing(0.15f, 0.55f, 0.15f, 1f)))
            resting = target.mod(360f)
            rotation.snapTo(resting)
            picked = options[index]
            winner = index
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            spinning = false
        }
    }

    Column(
        Modifier.fillMaxSize().paper().safeDrawingPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Label(wheel?.name ?: "Spin the wheel")
            Text(
                if (under >= 0) options[under] else "?",
                style = type.displayMedium,
                color = colors.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
        Image(
            painterResource(R.drawable.location_indicator),
            contentDescription = null,
            colorFilter = ColorFilter.tint(colors.ink),
            modifier = Modifier.padding(vertical = 8.dp).size(40.dp, 35.dp),
        )

        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            val dial = min(maxWidth * DIAL_WIDTH, maxHeight)
            Box(Modifier.requiredSize(dial), contentAlignment = Alignment.Center) {
                WheelDial(options, winner, Modifier.fillMaxSize().graphicsLayer { rotationZ = rotation.value })
                Box(
                    Modifier
                        .size(dial * HUB)
                        .clip(CircleShape)
                        .background(colors.ink)
                        .clickable(enabled = !spinning, role = Role.Button) {
                            if (ready) spin() else sheet = Sheet.OPTIONS
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        if (ready) "SPIN" else "ADD",
                        style = type.headlineSmall.copy(fontWeight = FontWeight.Normal),
                        color = colors.paper,
                    )
                }
            }
        }

        Box(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp), contentAlignment = Alignment.Center) {
            val result = picked
            when {
                context.store.damaged -> Text("The data file cannot be read, so wheels are not saved.", style = type.bodyMedium, color = colors.ink)
                result != null -> Panel(Modifier.fillMaxWidth(), color = colors.yellow) {
                    Label("Last pick ✦")
                    Text("$result. Decision made!", style = type.titleLarge, color = colors.ink)
                }
                !ready -> Text("Add at least two options.", style = type.titleMedium, color = colors.ink)
                else -> Text(
                    if (spinning) "Spinning…" else "${options.size} choices",
                    style = type.titleMedium,
                    color = colors.ink,
                )
            }
        }

        Row(
            Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            CornerButton(R.drawable.ic_list, "Options", !spinning) { sheet = Sheet.OPTIONS }
            CornerButton(R.drawable.ic_wheels, "Wheels", !spinning) { sheet = Sheet.WHEELS }
        }
    }

    fun change(next: (List<Wheel>) -> List<Wheel>) {
        context.store.update { it.copy(wheels = next(it.wheels)) }
    }

    when (sheet) {
        Sheet.OPTIONS -> PaperSheet({ sheet = Sheet.NONE }) {
            OptionsSheet(wheel) { next ->
                val id = wheel?.id ?: UUID.randomUUID().toString()
                chosen = id
                change { all ->
                    if (all.any { it.id == id }) {
                        all.map { if (it.id == id) it.copy(options = next) else it }
                    } else {
                        all + Wheel(id, "My wheel", next)
                    }
                }
            }
        }
        Sheet.WHEELS -> PaperSheet({ sheet = Sheet.NONE }) {
            WheelsSheet(
                data.wheels,
                wheel,
                onPick = { chosen = it },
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
        Sheet.NONE -> Unit
    }
}

/** The square button of the compass corners. */
@Composable
private fun CornerButton(icon: Int, label: String, enabled: Boolean, onClick: () -> Unit) {
    val ink = Arsenal.colors.ink
    Box(
        Modifier
            .size(52.dp)
            .background(ink, Arsenal.shape)
            .padding(end = Arsenal.shadow, bottom = Arsenal.shadow)
            .background(Arsenal.colors.surface, Arsenal.shape)
            .border(Arsenal.border, ink, Arsenal.shape)
            .clip(Arsenal.shape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Image(painterResource(icon), null, Modifier.size(24.dp), colorFilter = ColorFilter.tint(ink))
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

@Composable
private fun OptionsSheet(wheel: Wheel?, onChange: (List<String>) -> Unit) {
    val options = wheel?.options.orEmpty()
    val type = MaterialTheme.typography
    var typed by rememberSaveable { mutableStateOf("") }
    fun add() {
        val option = typed.trim()
        if (option.isEmpty() || options.size >= MAX_OPTIONS) return
        onChange(options + option)
        typed = ""
    }

    Label("The options · ${options.size} of $MAX_OPTIONS")
    options.forEachIndexed { i, option ->
        key(i) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(Arsenal.colors.surface, Arsenal.shape)
                    .border(Arsenal.thinBorder, Arsenal.colors.ink, Arsenal.shape)
                    .padding(start = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(option, Modifier.weight(1f), style = type.bodyLarge)
                Box(
                    Modifier
                        .size(48.dp)
                        .clickable(role = Role.Button) { onChange(options.filterIndexed { j, _ -> j != i }) }
                        .semantics { contentDescription = "Remove $option" },
                    contentAlignment = Alignment.Center,
                ) { Text("✕", style = type.titleMedium) }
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
            modifier = Modifier.fillMaxWidth(),
        )
        InkButton("+ Add option", ::add)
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
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        wheels.forEach { Chip(it.name, it.id == current?.id) { onPick(it.id) } }
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        InkButton("+ New", { name = ""; dialog = "new" })
        if (current != null) {
            InkButton("Rename", { name = current.name; dialog = "rename" }, color = Arsenal.colors.surface)
            InkButton("Delete", { dialog = "delete" }, color = Arsenal.colors.surface)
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
                onConfirm = { onDelete(it.id); dialog = "" },
                onDismiss = { dialog = "" },
            ) { Text("Its options go with it.", style = MaterialTheme.typography.bodyLarge) }
        }
    }
}
