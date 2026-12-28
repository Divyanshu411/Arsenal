package app.arsenal.tracker.ui

import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.arsenal.Screen
import app.arsenal.design.R as DesignR
import app.arsenal.reminders.ui.NotificationGate
import app.arsenal.store
import app.arsenal.tracker.Product
import app.arsenal.tracker.checkNow
import app.arsenal.tracker.checking
import app.arsenal.tracker.editProducts
import app.arsenal.tracker.money
import app.arsenal.tracker.scheduleChecks
import app.arsenal.ui.Arsenal
import app.arsenal.ui.Chip
import app.arsenal.ui.Field
import app.arsenal.ui.InkButton
import app.arsenal.ui.InkDialog
import app.arsenal.ui.Label
import app.arsenal.ui.Page
import app.arsenal.ui.Panel
import app.arsenal.ui.Stamp
import java.io.File
import java.net.URL
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val intervals = listOf(1, 3, 6, 12, 24)

private fun day(at: Long, pattern: String = "d MMM") =
    Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern(pattern))

/** Fetched once, then kept in the cache. */
@Composable
private fun Picture(url: String?, modifier: Modifier) {
    val context = LocalContext.current
    val bitmap by produceState<android.graphics.Bitmap?>(null, url) {
        if (url == null) return@produceState
        value = withContext(Dispatchers.IO) {
            runCatching {
                val file = File(context.cacheDir, "price-${url.hashCode()}")
                if (!file.exists()) {
                    val connection = URL(url).openConnection().apply {
                        connectTimeout = 15_000
                        readTimeout = 15_000
                    }
                    val part = File(file.path + ".part")
                    connection.getInputStream().use { from -> part.outputStream().use { from.copyTo(it) } }
                    part.renameTo(file)
                }
                // Shown small, so a large photograph is read at a fraction of its size.
                val size = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(file.path, size)
                val options = BitmapFactory.Options().apply {
                    inSampleSize = (maxOf(size.outWidth, size.outHeight) / 320).coerceAtLeast(1)
                }
                BitmapFactory.decodeFile(file.path, options)
            }.getOrNull()
        }
    }
    bitmap?.let { Image(it.asImageBitmap(), null, modifier, contentScale = ContentScale.Fit) }
}

/** "▼ 12%" against the price it was first tracked at. */
@Composable
private fun Change(product: Product) {
    val first = product.history.firstOrNull()?.price ?: return
    val percent = (abs(product.price - first) / first * 100).roundToInt()
    if (percent == 0) return
    val down = product.price < first
    Stamp((if (down) "▼ " else "▲ ") + "$percent%", if (down) Arsenal.colors.leaf else Arsenal.colors.red)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PricesScreen(onOpen: (Screen) -> Unit) {
    val context = LocalContext.current
    val data by context.store.data.collectAsState()
    val busy by checking.collectAsState()
    Page("Prices") {
        NotificationGate()
        InkButton(
            "Track a price", { onOpen(Screen.Pick(null)) },
            Modifier.fillMaxWidth(), color = Arsenal.colors.yellow, icon = DesignR.drawable.ic_ui_add,
        )
        if (data.products.isEmpty()) {
            Panel(Modifier.fillMaxWidth()) { Text("Nothing tracked yet.") }
            return@Page
        }
        InkButton(
            if (busy.isEmpty()) "Check all" else "Checking…",
            { checkNow(context, data.products.filterNot { it.paused }.map { it.id }) },
            Modifier.fillMaxWidth(), color = Arsenal.colors.surface, icon = DesignR.drawable.ic_ui_refresh,
            enabled = busy.isEmpty(),
        )
        data.products.forEach { product ->
            Panel(Modifier.fillMaxWidth(), onClick = { onOpen(Screen.Product(product.id)) }) {
                Row(horizontalArrangement = Arrangement.spacedBy(Arsenal.gap)) {
                    Picture(product.image, Modifier.size(64.dp))
                    androidx.compose.foundation.layout.Column(
                        verticalArrangement = Arrangement.spacedBy(Arsenal.tight),
                    ) {
                        Text(
                            product.name, style = MaterialTheme.typography.titleSmall,
                            maxLines = 2, overflow = TextOverflow.Ellipsis,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(Arsenal.tight)) {
                            Text(money(product.price, product.currency), style = MaterialTheme.typography.titleLarge)
                            Change(product)
                        }
                        when {
                            product.id in busy -> Label("Checking…")
                            product.paused -> Label("Paused")
                            product.outOfStock -> Label("Out of stock")
                            product.error != null -> Label(product.error)
                        }
                    }
                }
            }
        }
        Label("Check every")
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(Arsenal.tight),
            verticalArrangement = Arrangement.spacedBy(Arsenal.tight),
        ) {
            intervals.forEach { hours ->
                Chip("$hours h", data.priceHours == hours) {
                    if (context.store.update { it.copy(priceHours = hours) }) scheduleChecks(context, hours)
                }
            }
        }
    }
}

/** A line stepping from one price to the next, up to now. */
@Composable
private fun Chart(product: Product) {
    val line = Arsenal.colors.ink
    val target = Arsenal.colors.red
    val points = product.history
    if (points.isEmpty()) return
    val low = points.minOf { it.price }
    val high = points.maxOf { it.price }
    Panel(Modifier.fillMaxWidth()) {
        Label("Highest ${money(high, product.currency)}")
        Canvas(Modifier.fillMaxWidth().height(140.dp).padding(vertical = 4.dp)) {
            val from = points.first().at
            val span = (maxOf(product.checkedAt ?: from, points.last().at) - from).coerceAtLeast(1)
            fun x(at: Long) = size.width * (at - from) / span
            // A price that never moved runs through the middle.
            fun y(price: Double) =
                if (high == low) size.height / 2 else (size.height * (high - price) / (high - low)).toFloat()
            val path = Path().apply {
                moveTo(0f, y(points.first().price))
                points.zipWithNext().forEach { (before, after) ->
                    lineTo(x(after.at), y(before.price))
                    lineTo(x(after.at), y(after.price))
                }
                lineTo(size.width, y(points.last().price))
            }
            drawPath(path, line, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            product.target?.takeIf { it in low..high }?.let {
                drawLine(target, Offset(0f, y(it)), Offset(size.width, y(it)), 2.dp.toPx())
            }
        }
        Label("Lowest ${money(low, product.currency)}")
        Label("Since ${day(points.first().at, "d MMM yyyy")}")
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProductScreen(id: String, onOpen: (Screen) -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val data by context.store.data.collectAsState()
    val busy by checking.collectAsState()
    val product = data.products.firstOrNull { it.id == id }
    var editing by rememberSaveable { mutableStateOf(false) }
    var deleting by rememberSaveable { mutableStateOf(false) }

    Page("Price") {
        if (product == null) {
            Panel(Modifier.fillMaxWidth()) { Text("This product is no longer tracked.") }
            return@Page
        }
        fun change(f: (Product) -> Product) =
            editProducts(context) { all -> all.map { if (it.id == id) f(it) else it } }

        Panel(Modifier.fillMaxWidth()) {
            Picture(product.image, Modifier.fillMaxWidth().height(160.dp))
            Text(product.name, style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(Arsenal.tight)) {
                Text(money(product.price, product.currency), style = MaterialTheme.typography.headlineMedium)
                Change(product)
            }
            product.target?.let { Label("Target ${money(it, product.currency)}") }
            if (product.outOfStock) Label("Out of stock")
            product.checkedAt?.let { Label("Checked ${day(it, "d MMM, HH:mm")}") }
        }
        product.error?.let { Panel(Modifier.fillMaxWidth(), color = Arsenal.colors.red) { Text(it) } }
        product.pending?.let {
            Panel(Modifier.fillMaxWidth(), color = Arsenal.colors.yellow) {
                Text("Read ${money(it, product.currency)}. Checking again before believing it.")
            }
        }
        InkButton(
            if (id in busy) "Checking…" else "Check now", { checkNow(context, listOf(id)) },
            Modifier.fillMaxWidth(), color = Arsenal.colors.yellow, icon = DesignR.drawable.ic_ui_refresh,
            enabled = id !in busy,
        )
        InkButton(
            "Open in browser",
            { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(product.url))) } },
            Modifier.fillMaxWidth(), color = Arsenal.colors.surface, icon = DesignR.drawable.ic_ui_next,
        )
        Chart(product)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(Arsenal.tight),
            verticalArrangement = Arrangement.spacedBy(Arsenal.tight),
        ) {
            Chip("Tell me of rises", product.notifyRise) { change { it.copy(notifyRise = !it.notifyRise) } }
            Chip("Desktop site", product.desktop) { change { it.copy(desktop = !it.desktop) } }
            Chip("Paused", product.paused) { change { it.copy(paused = !it.paused) } }
        }
        InkButton(
            "Edit", { editing = true }, Modifier.fillMaxWidth(),
            color = Arsenal.colors.surface, icon = DesignR.drawable.ic_ui_edit,
        )
        InkButton(
            "Pick the price again", { onOpen(Screen.Repick(id)) }, Modifier.fillMaxWidth(),
            color = Arsenal.colors.surface, icon = DesignR.drawable.ic_ui_undo,
        )
        InkButton(
            "Delete", { deleting = true }, Modifier.fillMaxWidth(),
            color = Arsenal.colors.surface, icon = DesignR.drawable.ic_ui_trash,
        )

        if (editing) {
            var name by rememberSaveable { mutableStateOf(product.name) }
            var target by rememberSaveable { mutableStateOf(product.target?.let(::plainNumber).orEmpty()) }
            InkDialog("Edit", "Save", {
                change { it.copy(name = name.trim().ifEmpty { it.name }, target = target.toDoubleOrNull()) }
                editing = false
            }, { editing = false }) {
                androidx.compose.foundation.layout.Column(
                    verticalArrangement = Arrangement.spacedBy(Arsenal.gap),
                ) {
                    Field(name, { name = it }, "Name")
                    Field(target, { target = amount(it) }, "Target price", link = true)
                }
            }
        }
        if (deleting) {
            InkDialog(
                "Stop tracking?", "Delete",
                onConfirm = {
                    deleting = false
                    onBack()
                    editProducts(context) { all -> all.filterNot { it.id == id } }
                },
                onDismiss = { deleting = false },
                confirmIcon = DesignR.drawable.ic_ui_trash,
            ) { Text("Its price history goes too.") }
        }
    }
}

/** Only what a price is made of. */
fun amount(text: String) = text.filter { it.isDigit() || it == '.' }.take(12)

fun plainNumber(value: Double) = if (value % 1.0 == 0.0) value.toLong().toString() else value.toString()
