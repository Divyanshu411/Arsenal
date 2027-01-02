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
import android.os.Build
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
import app.arsenal.reminders.Medicine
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

class DaysWidget : ArsenalWidget() {
    override fun onDeleted(context: Context, ids: IntArray) = ids.forEach { chooseEvent(context, it, null) }
}
class EventsWidget : ArsenalWidget()
class MedicineWidget : ArsenalWidget()

/** For the changes that come with time alone. */
class WidgetRefreshReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = updateWidgets(context)
}

private fun chosen(context: Context) = context.getSharedPreferences("widgets", Context.MODE_PRIVATE)

/** The event one countdown widget was set to, or null for the nearest. */
fun chosenEvent(context: Context, widget: Int): String? = chosen(context).getString("days_$widget", null)

fun chooseEvent(context: Context, widget: Int, event: String?) =
    chosen(context).edit().putString("days_$widget", event).apply()

private typealias Render = (Context, Int, Int, Int, AppData?, LocalDateTime) -> RemoteViews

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
            manager.updateAppWidget(id, render(context, id, width, height, data, now))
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
private fun days(context: Context, id: Int, width: Int, height: Int, data: AppData?, now: LocalDateTime): RemoteViews {
    val painter = Painter(context, width, height)
    val next = data?.let { highlighted(it, now.toLocalDate(), chosenEvent(context, id)) }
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
        text(event.title, panel.left + 36, panel.top + 17, 15f, onAccent, panel.width() - 56)
        // Says that the title can be tapped, to pick another event.
        chevron(panel.right - 12, panel.top + 17, onAccent)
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
    val description = "${event.title}: ${if (days == 0L) "today" else "${abs(days)} $word"}"
    return views(context, painter, "events", description).apply {
        val pick = Intent(context, PickEventActivity::class.java)
            .setData(Uri.parse("arsenal://pick/$id"))
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        setViewVisibility(R.id.widget_pick, View.VISIBLE)
        setOnClickPendingIntent(
            R.id.widget_pick,
            PendingIntent.getActivity(context, 0, pick, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT),
        )
    }
}

private const val ROW = 36f

/** As many of the coming events as there is room for. */
private fun events(context: Context, @Suppress("UNUSED_PARAMETER") id: Int, width: Int, height: Int, data: AppData?, now: LocalDateTime): RemoteViews {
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

private const val DOSE_ROW = 56f

/** Panel edges inside the widget, as laid out in widget_medicine_list.xml. */
private const val LIST_LEFT = 9
private const val LIST_TOP = 39
private const val LIST_RIGHT = 14
private const val LIST_BOTTOM = 14

/** Today's doses, each still to take with its own button, and those taken marked so. */
private fun medicine(
    context: Context, @Suppress("UNUSED_PARAMETER") id: Int, width: Int, height: Int, data: AppData?,
    now: LocalDateTime,
): RemoteViews {
    val painter = Painter(context, width, height)
    val list = data?.let { medicineList(it, now) }
    val rows = list?.rows.orEmpty().mapNotNull { item ->
        data?.medicines?.firstOrNull { it.id == item.dose.medicineId }?.let { item to it }
    }
    val allTaken = list != null && list.total > 0 && list.taken == list.total
    if (rows.isEmpty()) {
        val body = when {
            list == null -> DAMAGED
            list.total == 0 -> "Nothing today"
            else -> "Done for today"
        }
        painter.message("Medicine", body, painter.yellow)
    } else {
        with(painter) {
            val due = rows.any { it.first.state == TodayState.DUE || it.first.state == TodayState.MISSED }
            frame(if (due) red else if (allTaken) leaf else sky, 30f)
            text("Medicine", panel.left + 10, panel.top + 15, 16f, onAccent)
            text(
                "${list!!.taken} of ${list.total} taken", panel.right - 10, panel.top + 15, 11f, onAccent,
                monospaced = true, align = Paint.Align.RIGHT,
            )
        }
    }

    val views = RemoteViews(context.packageName, R.layout.widget_medicine_list).apply {
        setImageViewBitmap(R.id.widget_picture, painter.bitmap)
        setContentDescription(R.id.widget_picture, "Medicine")
        setOnClickPendingIntent(R.id.widget_picture, open(context, "medicine"))
    }
    val rowWidth = width - LIST_LEFT - LIST_RIGHT
    val drawn = rows.map { (item, medicine) -> doseRow(context, rowWidth, item, medicine, now) }
    fun taken(item: ToTake) = Intent()
        .putExtra(EXTRA_MEDICINE, item.dose.medicineId)
        .putExtra(EXTRA_DUE, item.dose.due.toString())

    // The button is the only thing on a row that does anything.
    fun receiver(data: Uri) = Intent(context, ActionReceiver::class.java).setAction(ACTION_TAKEN).setData(data)

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        // A scrolling list. Each row fills its own dose into the one intent, which must be mutable.
        views.setViewVisibility(R.id.widget_rows, View.GONE)
        views.setViewVisibility(R.id.widget_list, if (rows.isEmpty()) View.GONE else View.VISIBLE)
        views.setPendingIntentTemplate(
            R.id.widget_list,
            PendingIntent.getBroadcast(
                context, 0, receiver(Uri.parse("arsenal://widget/dose")),
                PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            ),
        )
        val items = RemoteViews.RemoteCollectionItems.Builder().setHasStableIds(true).setViewTypeCount(1)
        rows.zip(drawn).forEach { (row, view) ->
            val item = row.first
            view.setOnClickFillInIntent(R.id.widget_button, taken(item))
            items.addItem("${item.dose.medicineId}/${item.dose.due}".hashCode().toLong(), view)
        }
        views.setRemoteAdapter(R.id.widget_list, items.build())
    } else {
        // No list without a service before Android 12: as many rows as fit.
        views.setViewVisibility(R.id.widget_list, View.GONE)
        views.removeAllViews(R.id.widget_rows)
        val fit = ((height - LIST_TOP - LIST_BOTTOM) / DOSE_ROW).toInt().coerceAtLeast(1)
        rows.zip(drawn).take(fit).forEach { (row, view) ->
            val item = row.first
            val intent = receiver(Uri.parse("arsenal://dose/${Uri.encode(item.dose.medicineId)}/${item.dose.due}"))
                .putExtras(taken(item))
            view.setOnClickPendingIntent(
                R.id.widget_button,
                PendingIntent.getBroadcast(
                    context, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                ),
            )
            views.addView(R.id.widget_rows, view)
        }
    }
    return views
}

private fun doseRow(context: Context, width: Int, item: ToTake, medicine: Medicine, now: LocalDateTime): RemoteViews {
    // Drawn less sharply than the frame, so that a long list stays within what a widget may send.
    val painter = Painter(context, width, DOSE_ROW.toInt(), maxDensity = 2.5f)
    val pattern = if (DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm a"
    val time = item.ringsAt.toLocalTime().format(DateTimeFormatter.ofPattern(pattern, Locale.ENGLISH))
    val taken = item.state == TodayState.TAKEN
    val late = item.state == TodayState.DUE || item.state == TodayState.MISSED
    val note = when {
        item.state == TodayState.MISSED -> "Missed $time"
        item.state == TodayState.DUE -> "Now $time"
        item.ringsAt.toLocalDate() != now.toLocalDate() -> "Tomorrow $time"
        else -> time
    }
    with(painter) {
        val button = RectF(width - 86f, 11f, width - 8f, 43f)
        val room = button.left - 46
        icon(formIcon(medicine.form), 6f, 12f, 32f)
        text(medicine.name, 44f, 19f, 15f, max = room)
        text(
            "$note · ${doseLine(medicine)}", 44f, 38f, 10f, if (late) red else muted, room,
            monospaced = true,
        )
        if (taken) {
            // Flat and green: it says what has happened, not what can be pressed.
            box(button, leaf)
            text(
                "✓ Taken", button.centerX(), button.centerY(), 14f, onAccent,
                button.width() - 8, align = Paint.Align.CENTER, fit = true,
            )
        } else {
            box(button, surface, offset = 3f)
            val empty = RectF(button.left + 12, button.centerY() - 6, button.left + 24, button.centerY() + 6)
            box(empty, surface, corner = 2f)
            text("Take", empty.right + 8, button.centerY(), 14f, ink, button.right - empty.right - 12, fit = true)
        }
        line(0f, DOSE_ROW - 0.75f, width.toFloat(), DOSE_ROW - 0.75f, width = 1.5f)
    }
    return RemoteViews(context.packageName, R.layout.widget_dose_row).apply {
        setImageViewBitmap(R.id.widget_picture, painter.bitmap)
        setContentDescription(R.id.widget_picture, "${medicine.name}, $note, ${doseLine(medicine)}")
        val label = context.getString(if (taken) R.string.widget_taken else R.string.widget_take)
        setContentDescription(R.id.widget_button, "$label: ${medicine.name}")
    }
}
