package app.arsenal.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Paint
import android.graphics.RectF
import android.net.Uri
import android.os.Bundle
import android.text.format.DateFormat
import android.view.View
import android.widget.RemoteViews
import app.arsenal.ArsenalActivity
import app.arsenal.EXTRA_SCREEN
import app.arsenal.reminders.ACTION_TAKEN
import app.arsenal.reminders.ActionReceiver
import app.arsenal.reminders.AppData
import app.arsenal.reminders.EXTRA_DUE
import app.arsenal.reminders.EXTRA_MEDICINE
import app.arsenal.reminders.Event
import app.arsenal.reminders.TodayState
import app.arsenal.reminders.doseLine
import app.arsenal.reminders.upcoming
import app.arsenal.store
import app.arsenal.ui.eventIcon
import app.arsenal.ui.formIcon
import uk.akane.omni.R
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.min

/** Redraws when a widget is added or resized; everything else calls [updateWidgets]. */
abstract class ArsenalWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = updateWidgets(context)

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) =
        updateWidgets(context)
}

class DaysWidget : ArsenalWidget()
class EventsWidget : ArsenalWidget()
class MedicineWidget : ArsenalWidget()

/** For the changes that come with time alone. */
class WidgetRefreshReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = updateWidgets(context)
}

private typealias Render = (Context, Int, Int, AppData?, LocalDateTime) -> RemoteViews

/** Draws every Arsenal widget on the home screen again. Costs nothing when there is none. */
fun updateWidgets(context: Context) {
    val manager = AppWidgetManager.getInstance(context) ?: return
    val store = context.store
    val data = store.data.value.takeUnless { store.damaged }
    val now = LocalDateTime.now()
    var shown = false
    val kinds: List<Pair<Class<out ArsenalWidget>, Render>> = listOf(
        DaysWidget::class.java to ::days,
        EventsWidget::class.java to ::events,
        MedicineWidget::class.java to ::medicine,
    )
    for ((kind, render) in kinds) {
        for (id in manager.getAppWidgetIds(ComponentName(context, kind))) {
            shown = true
            val options = manager.getAppWidgetOptions(id)
            // Upright, a widget is as wide as the smallest width and as tall as the largest height.
            val width = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH).takeIf { it > 0 } ?: 180
            val height = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT).takeIf { it > 0 } ?: 140
            manager.updateAppWidget(id, render(context, width, height, data, now))
        }
    }
    if (shown && data != null) {
        val refresh = PendingIntent.getBroadcast(
            context, 0, Intent(context, WidgetRefreshReceiver::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        // Does not wake the phone: nobody is looking at a widget on a sleeping screen.
        context.getSystemService(AlarmManager::class.java).set(
            AlarmManager.RTC,
            nextRefresh(data, now).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
            refresh,
        )
    }
}

private fun open(context: Context, screen: String): PendingIntent = PendingIntent.getActivity(
    context, 0,
    Intent(context, ArsenalActivity::class.java)
        // The data URI keeps this apart from the other widgets' and the notifications' intents.
        .setData(Uri.parse("arsenal://open/$screen"))
        .putExtra(EXTRA_SCREEN, screen)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
)

private fun views(context: Context, painter: Painter, screen: String, description: String) =
    RemoteViews(context.packageName, R.layout.widget_picture).apply {
        setImageViewBitmap(R.id.widget_picture, painter.bitmap)
        setContentDescription(R.id.widget_picture, description)
        setOnClickPendingIntent(R.id.widget_picture, open(context, screen))
        setViewVisibility(R.id.widget_button, View.GONE)
    }

private const val DAMAGED = "Open Arsenal"

private fun Painter.message(title: String, body: String, band: Int) {
    val top = frame(band, 30f)
    text(title, panel.left + 10, panel.top + 15, 14f, onAccent, panel.width() - 20)
    speedLines(RectF(panel.left, top, panel.right, panel.bottom), panel.centerX(), (top + panel.bottom) / 2)
    text(
        body, panel.centerX(), (top + panel.bottom) / 2, 18f, max = panel.width() - 20,
        align = Paint.Align.CENTER, fit = true,
    )
}

private fun shortDate(event: Event): String = LocalDate.parse(event.date).format(
    DateTimeFormatter.ofPattern(if (event.yearly) "d MMM · 'yearly'" else "d MMM yyyy", Locale.ENGLISH),
)

private fun Painter.bandFor(days: Long) = if (days == 0L) red else if (days > 0) sky else yellow

/** The nearest event, as one big countdown. */
private fun days(context: Context, width: Int, height: Int, data: AppData?, now: LocalDateTime): RemoteViews {
    val painter = Painter(context, width, height)
    val next = data?.let { upcoming(it, now.toLocalDate()).firstOrNull() }
    if (next == null) {
        painter.message("Days Matter", if (data == null) DAMAGED else "No events yet", painter.yellow)
        return views(context, painter, "events", "Days Matter")
    }
    val (event, days) = next
    val word = if (days == 0L) "" else if (days > 0) {
        if (days == 1L) "day left" else "days left"
    } else if (days == -1L) "day since" else "days since"
    with(painter) {
        val top = frame(bandFor(days), 34f)
        icon(eventIcon(event.icon), panel.left + 7, panel.top + 5, 24f)
        text(event.title, panel.left + 36, panel.top + 17, 15f, onAccent, panel.width() - 44)
        val footer = panel.bottom - 22
        val body = RectF(panel.left, top, panel.right, footer)
        speedLines(body, body.centerX(), body.centerY())
        val wordRoom = if (word.isEmpty()) 0f else 14f
        val size = min((body.height() - wordRoom) * 0.95f, 76f)
        text(
            if (days == 0L) "Today" else abs(days).toString(), body.centerX(), body.centerY() - wordRoom / 2,
            size, max = body.width() - 16, align = Paint.Align.CENTER, fit = true,
        )
        if (word.isNotEmpty()) {
            text(word, body.centerX(), body.bottom - 10, 11f, muted, monospaced = true, align = Paint.Align.CENTER)
        }
        line(panel.left, footer, panel.right, footer, width = 1.5f)
        text(
            shortDate(event), panel.centerX(), footer + 11, 11f, max = panel.width() - 12,
            monospaced = true, align = Paint.Align.CENTER, fit = true,
        )
    }
    return views(context, painter, "events", "${event.title}: ${if (days == 0L) "today" else "${abs(days)} $word"}")
}

private const val ROW = 36f

/** As many of the coming events as there is room for. */
private fun events(context: Context, width: Int, height: Int, data: AppData?, now: LocalDateTime): RemoteViews {
    val painter = Painter(context, width, height)
    val all = data?.let { upcoming(it, now.toLocalDate()) }.orEmpty()
    if (all.isEmpty()) {
        painter.message("Events", if (data == null) DAMAGED else "No events yet", painter.yellow)
        return views(context, painter, "events", "Events")
    }
    val rows = mutableListOf<String>()
    with(painter) {
        val top = frame(yellow, 30f)
        val count = ((panel.bottom - top) / ROW).toInt().coerceIn(1, all.size)
        text("Events", panel.left + 10, panel.top + 15, 16f, onAccent)
        if (all.size > count) {
            val more = RectF(panel.right - 46, panel.top + 6, panel.right - 8, panel.top + 24)
            box(more, surface, border = 1.5f)
            text("+${all.size - count}", more.centerX(), more.centerY(), 11f, monospaced = true, align = Paint.Align.CENTER)
        }
        val rowHeight = (panel.bottom - top) / count
        all.take(count).forEachIndexed { i, (event, days) ->
            val y = top + i * rowHeight
            val middle = y + rowHeight / 2
            if (i > 0) line(panel.left, y, panel.right, y, width = 1.5f)
            icon(eventIcon(event.icon), panel.left + 8, middle - 13, 26f)
            val chip = RectF(panel.right - 72, middle - 12, panel.right - 10, middle + 12)
            val room = chip.left - panel.left - 50
            text(event.title, panel.left + 42, middle - 7, 14f, max = room)
            text(shortDate(event), panel.left + 42, middle + 8, 10f, muted, room, monospaced = true)
            box(chip, bandFor(days), offset = 2f, border = 1.5f)
            val count = if (days == 0L) "Today" else if (days > 0) "${days}d" else "${-days}d ago"
            text(
                count, chip.centerX(), chip.centerY(), 14f, onAccent, chip.width() - 8,
                align = Paint.Align.CENTER, fit = true,
            )
            rows += "${event.title} $count"
        }
    }
    return views(context, painter, "events", "Events: " + rows.joinToString(", "))
}

/** The dose that matters now, with a button to take it. */
private fun medicine(context: Context, width: Int, height: Int, data: AppData?, now: LocalDateTime): RemoteViews {
    val painter = Painter(context, width, height)
    val card = data?.let { medicineCard(it, now) }
    val dose = card?.dose
    val medicine = dose?.let { d -> data.medicines.firstOrNull { it.id == d.medicineId } }
    if (card == null || card.total == 0) {
        painter.message("Medicine", if (card == null) DAMAGED else "Nothing today", painter.yellow)
        return views(context, painter, "medicine", "Medicine")
    }
    val time = card.ringsAt?.toLocalTime()?.format(
        DateTimeFormatter.ofPattern(if (DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm a", Locale.ENGLISH),
    ).orEmpty()
    val takeable = medicine != null && (card.state == TodayState.DUE || card.state == TodayState.MISSED)
    val allTaken = card.taken == card.total
    val title = when (card.state) {
        TodayState.DUE -> "Take now"
        TodayState.MISSED -> "Missed"
        TodayState.UPCOMING -> "Next dose"
        else -> if (allTaken) "All done" else "Done for today"
    }
    with(painter) {
        val band = when {
            takeable -> red
            medicine != null -> sky
            allTaken -> leaf
            else -> yellow
        }
        val top = frame(band, 30f)
        text(title, panel.left + 10, panel.top + 15, 16f, onAccent)
        text(time, panel.right - 10, panel.top + 15, 13f, onAccent, monospaced = true, align = Paint.Align.RIGHT)

        // The button sits bottom right; its touch area in the layout matches.
        val button = RectF(panel.right - 96, panel.bottom - 48, panel.right - 8, panel.bottom - 8)
        // The name grows with the room there is, and sits in the middle of it.
        val room = panel.bottom - top - 24
        val scale = (room / 80).coerceIn(1f, 1.5f)
        val middle = top + maxOf(28 * scale, room / 2)
        val right = if (takeable && middle + 20 * scale > button.top) button.left - 8 else panel.right - 8
        val name = medicine?.name ?: "${card.taken} of ${card.total}"
        val detail = medicine?.let(::doseLine) ?: "doses taken today"
        val left = panel.left + 14 + 40 * scale
        if (medicine == null) speedLines(RectF(panel.left, top, panel.right, panel.bottom), panel.centerX(), middle)
        icon(
            medicine?.let { formIcon(it.form) } ?: R.drawable.ic_art_pill,
            panel.left + 8, middle - 20 * scale, 40 * scale,
        )
        text(name, left, middle - 10 * scale, 20 * scale, max = right - left)
        text(detail, left, middle + 11 * scale, 11 * scale, muted, right - left, monospaced = true)

        // How much of the day is taken: one block a dose.
        val barLeft = panel.left + 10
        val barRight = if (takeable) button.left - 12 else panel.right - 12
        val blocks = min(card.total, 10)
        val filled = card.taken * blocks / card.total
        val step = (barRight - barLeft) / blocks
        for (i in 0 until blocks) {
            val block = RectF(barLeft + i * step, panel.bottom - 17, barLeft + (i + 1) * step - 3, panel.bottom - 9)
            box(block, if (i < filled) leaf else surface, border = 1.5f)
        }
        if (takeable) {
            box(button, leaf, offset = 3f)
            text("✓ Take", button.centerX(), button.centerY(), 17f, onAccent, align = Paint.Align.CENTER)
        }
    }
    val described = listOf(title, medicine?.name.orEmpty(), time, "${card.taken} of ${card.total} taken")
        .filter { it.isNotBlank() }.joinToString(", ")
    return views(context, painter, "medicine", described).apply {
        if (takeable) {
            val intent = Intent(context, ActionReceiver::class.java)
                .setAction(ACTION_TAKEN)
                .setData(Uri.parse("arsenal://dose/${Uri.encode(dose.medicineId)}/${dose.due}"))
                .putExtra(EXTRA_MEDICINE, dose.medicineId)
                .putExtra(EXTRA_DUE, dose.due.toString())
            setViewVisibility(R.id.widget_button, View.VISIBLE)
            setOnClickPendingIntent(
                R.id.widget_button,
                PendingIntent.getBroadcast(
                    context, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                ),
            )
        }
    }
}
