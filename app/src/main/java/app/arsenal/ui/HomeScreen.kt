package app.arsenal.ui

import app.arsenal.design.R as DesignR
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import app.arsenal.Screen
import app.arsenal.reminders.AppData
import app.arsenal.reminders.DoseStatus
import app.arsenal.reminders.TodayState
import app.arsenal.reminders.markDose
import app.arsenal.reminders.nextDose
import app.arsenal.reminders.today
import app.arsenal.reminders.upcoming
import app.arsenal.reminders.ui.ImportButton
import app.arsenal.reminders.ui.daysLeftText
import app.arsenal.reminders.ui.rememberNow
import app.arsenal.reminders.ui.timeText
import app.arsenal.store
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyGridState
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import uk.akane.omni.R

/**
 * A tool: ours has a [screen], or an [activity] of its own; Omni's are known by their place in
 * its own list, [omni].
 */
private class Tool(
    val id: String,
    val name: String,
    val icon: Int,
    val screen: Screen? = null,
    val omni: Int = -1,
    val activity: Class<*>? = null,
)

private val tools = listOf(
    Tool("compass", "Compass", R.drawable.ic_art_compass, omni = 0),
    Tool("level", "Level", R.drawable.ic_art_level, omni = 1),
    Tool("ruler", "Ruler", R.drawable.ic_art_ruler, omni = 2),
    Tool("flashlight", "Flashlight", R.drawable.ic_art_flashlight, omni = 3),
    Tool("wheel", "Wheel", R.drawable.ic_art_wheel, Screen.Wheel),
    Tool("password", "Password", R.drawable.ic_art_password, Screen.Password),
    Tool("scanner", "Scanner", R.drawable.ic_art_scanner, activity = org.fairscan.app.MainActivity::class.java),
    Tool("torrent", "Torrent", R.drawable.ic_art_torrent, activity = org.proninyaroslav.libretorrent.MainActivity::class.java),
)

private val TILE_HEIGHT = 160.dp

/** Every tool as a tile in one grid; holding a tile picks it up to move it. */
@Composable
fun HomeScreen(onOpen: (Screen) -> Unit, onTool: (Int) -> Unit) {
    val context = LocalContext.current
    val data by context.store.data.collectAsState()
    val now = rememberNow()
    val colors = Arsenal.colors
    val type = MaterialTheme.typography
    val haptics = LocalHapticFeedback.current

    val prefs = remember { context.getSharedPreferences("home", Context.MODE_PRIVATE) }
    var order by remember {
        val all = listOf("medicine", "events") + tools.map { it.id }
        mutableStateOf(arranged(prefs.getString("order", null)?.split(',').orEmpty(), all))
    }
    val grid = rememberLazyGridState()
    val reorder = rememberReorderableLazyGridState(grid) { from, to ->
        order = moved(order, from.key as String, to.key as String)
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }
    // A damaged file is never written over, so anything added now would be lost.
    val shown = order.filterNot { context.store.damaged && (it == "medicine" || it == "events") }

    Box(Modifier.fillMaxSize().paper().safeDrawingPadding()) {
        LazyVerticalGrid(
            GridCells.Fixed(2),
            Modifier.fillMaxSize(),
            state = grid,
            contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 88.dp),
            horizontalArrangement = Arrangement.spacedBy(Arsenal.gap),
            verticalArrangement = Arrangement.spacedBy(Arsenal.gap),
        ) {
            item(key = "header", span = { GridItemSpan(maxLineSpan) }) {
                Column(verticalArrangement = Arrangement.spacedBy(Arsenal.gap)) {
                    Text(
                        buildAnnotatedString {
                            append("ARSENAL")
                            withStyle(SpanStyle(color = colors.red)) { append("✳") }
                        },
                        style = type.titleLarge,
                        color = colors.ink,
                    )
                    HorizontalDivider(thickness = 3.dp, color = colors.ink)

                    if (context.store.damaged) {
                        Panel(Modifier.fillMaxWidth(), color = colors.red) {
                            Text("The data file cannot be read.", style = type.titleMedium, color = colors.ink)
                            Text("It has been left untouched. Import a backup to carry on.", style = type.bodyMedium, color = colors.ink)
                            ImportButton()
                        }
                    }

                    Panel(Modifier.fillMaxWidth(), color = colors.yellow) {
                        Label(now.format(DateTimeFormatter.ofPattern("EEEE · d MMMM")))
                        Spacer(Modifier.height(10.dp))
                        Text("Make today\ncount.", style = type.headlineLarge, color = colors.ink)
                    }
                }
            }

            items(shown, key = { it }) { id ->
                ReorderableItem(reorder, key = id) { dragging ->
                    val tile = Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            val scale = if (dragging) 1.05f else 1f
                            scaleX = scale
                            scaleY = scale
                        }
                    // Inside the tile's click, so that letting go after a hold does not also open it.
                    val hold = Modifier.longPressDraggableHandle(
                        onDragStarted = { haptics.performHapticFeedback(HapticFeedbackType.LongPress) },
                        onDragStopped = { prefs.edit().putString("order", order.joinToString(",")).apply() },
                    )
                    when (id) {
                        "medicine" -> MedicineTile(data, now, tile, hold) { onOpen(Screen.Medicine) }
                        "events" -> EventsTile(data, now, tile, hold) { onOpen(Screen.Events) }
                        else -> tools.first { it.id == id }.let { tool ->
                            Panel(
                                tile,
                                onClick = {
                                    when {
                                        tool.screen != null -> onOpen(tool.screen)
                                        tool.activity != null -> context.startActivity(Intent(context, tool.activity))
                                        else -> onTool(tool.omni)
                                    }
                                },
                                inner = hold.fillMaxWidth().heightIn(min = TILE_HEIGHT),
                            ) {
                                ArtIcon(tool.icon, 64.dp)
                                Spacer(Modifier.weight(1f))
                                Text(tool.name, style = type.titleMedium, color = colors.ink)
                            }
                        }
                    }
                }
            }
        }
        InkIconButton(
            ImageVector.vectorResource(DesignR.drawable.ic_ui_settings), "Settings",
            { onOpen(Screen.Settings) },
            Modifier.align(Alignment.BottomEnd).padding(16.dp),
        )
    }
}

@Composable
private fun MedicineTile(
    data: AppData,
    now: LocalDateTime,
    modifier: Modifier,
    hold: Modifier,
    onClick: () -> Unit,
) {
    val context = LocalContext.current
    val colors = Arsenal.colors
    val type = MaterialTheme.typography
    val next = nextDose(today(data, now))
    val medicine = next?.let { n -> data.medicines.firstOrNull { it.id == n.first.medicineId } }
    var marked by remember { mutableLongStateOf(0L) }
    Panel(
        modifier,
        color = colors.leaf,
        onClick = onClick,
        inner = hold.fillMaxWidth().heightIn(min = TILE_HEIGHT),
    ) {
        val due = next != null && medicine != null && next.second != TodayState.UPCOMING
        // A due dose needs the room for its button more than the picture does.
        if (!due) ArtIcon(R.drawable.ic_art_medicine, 64.dp)
        if (!due) Spacer(Modifier.weight(1f))
        if (next != null && medicine != null) {
            val state = when (next.second) {
                TodayState.DUE -> "Due"
                TodayState.MISSED -> "Missed"
                else -> "Next"
            }
            Label(state + " · " + timeText(context, next.first.due.toLocalTime()))
            Text(medicine.name, style = type.titleMedium, color = colors.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (due) {
                InkButton("Taken", {
                    // The tile moves on to the next dose; a double tap must not mark that too.
                    if (SystemClock.uptimeMillis() - marked > 1000) {
                        marked = SystemClock.uptimeMillis()
                        markDose(context, next.first, DoseStatus.TAKEN)
                    }
                }, icon = DesignR.drawable.ic_ui_check)
            }
        } else {
            Label("Medicine")
            Text("Nothing due", style = type.titleMedium, color = colors.ink)
        }
    }
}

@Composable
private fun EventsTile(
    data: AppData,
    now: LocalDateTime,
    modifier: Modifier,
    hold: Modifier,
    onClick: () -> Unit,
) {
    val colors = Arsenal.colors
    val type = MaterialTheme.typography
    val event = upcoming(data, now.toLocalDate()).firstOrNull { it.second != null }
    Panel(
        modifier,
        color = colors.sky,
        onClick = onClick,
        inner = hold.fillMaxWidth().heightIn(min = TILE_HEIGHT),
    ) {
        ArtIcon(event?.let { eventIcon(it.first.icon) } ?: R.drawable.ic_art_events, 64.dp)
        Spacer(Modifier.weight(1f))
        Label(event?.let { daysLeftText(it.second) } ?: "Events")
        Text(
            event?.first?.title ?: "Nothing soon",
            style = type.titleMedium, color = colors.ink, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
    }
}
