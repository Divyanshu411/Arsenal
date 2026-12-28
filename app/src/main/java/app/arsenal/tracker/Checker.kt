// Page loading ported from TrackUp (github.com/bbohra667/trackup, Apache-2.0).
package app.arsenal.tracker

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.webkit.JavascriptInterface
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import app.arsenal.ArsenalActivity
import app.arsenal.EXTRA_SCREEN
import app.arsenal.Screen
import app.arsenal.reminders.AppData
import app.arsenal.store
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import uk.akane.omni.R

const val PRICES = "prices"
private const val ID = "id"
private const val TIMEOUT_MS = 30_000L

val trackerJson = Json { ignoreUnknownKeys = true }

/** One of TrackUp's scripts, as it is. */
fun plainScript(context: Context, name: String): String =
    context.assets.open("tracker/$name.js").use { it.reader().readText() }

/** [body] with TrackUp's shared helpers in front. */
fun withHelpers(context: Context, body: String): String {
    val helpers = plainScript(context, "shared_preamble").replace("/*CURRENCY_RX*/", "/$currencyPattern/")
    return "(function() {\n$helpers\n$body\n})();"
}

fun script(context: Context, name: String, vararg values: Pair<String, String>): String =
    withHelpers(context, values.fold(plainScript(context, name)) { body, (placeholder, value) ->
        body.replace("/*$placeholder*/", value)
    })

private val main = Handler(Looper.getMainLooper())

/** Amazon's own product photo; empty on a page that does not mark one this way. */
private const val SHOP_PHOTO = "(function() {" +
    "var i = document.querySelector('#landingImage, #main-image, #imgBlkFront');" +
    "return i ? i.getAttribute('data-old-hires') || i.src : ''; })()"

private val trackers = listOf(
    "doubleclick.net", "google-analytics.com", "googletagmanager.com", "googlesyndication.com",
    "googleadservices.com", "connect.facebook.net", "amazon-adsystem.com", "hotjar.com", "criteo.com",
    "taboola.com", "outbrain.com", "scorecardresearch.com", "clarity.ms",
)
private val videos = listOf(".mp4", ".webm", ".m3u8", ".mpd", ".mov")

/** Loads the page out of sight and lets the script find the price; null if it never answers. */
@SuppressLint("SetJavaScriptEnabled")
private suspend fun readPage(context: Context, product: Product): Reading? = withContext(Dispatchers.Main) {
    val code = script(
        context, "background_extractor",
        "CONFIG_JSON" to product.config, "JS_BUDGET_MS" to "20000",
    )
    var view: WebView? = null
    try {
        withTimeoutOrNull(TIMEOUT_MS) {
            suspendCancellableCoroutine { done ->
                fun finish(reading: Reading?) {
                    if (done.isActive) done.resumeWith(Result.success(reading))
                }
                val web = WebView(context.applicationContext).also { view = it }
                web.prepare()
                web.settings.blockNetworkImage = true
                // A kept copy of the page would report an old price.
                web.settings.cacheMode = android.webkit.WebSettings.LOAD_NO_CACHE
                web.measure(exactly(1080), exactly(915))
                web.layout(0, 0, 1080, 915)
                web.addJavascriptInterface(
                    object {
                        @JavascriptInterface
                        fun onPriceResult(json: String) {
                            // Not web.post: a view that is never on screen only holds on to it.
                            main.post {
                                val reading = runCatching { trackerJson.decodeFromString<Reading>(json) }.getOrNull()
                                if (reading == null) finish(null)
                                else web.evaluateJavascript(SHOP_PHOTO) { raw ->
                                    val photo = runCatching { trackerJson.decodeFromString<String>(raw) }.getOrDefault("")
                                    finish(reading.copy(image = photo))
                                }
                            }
                        }
                    },
                    "PriceBridge",
                )
                web.webViewClient = object : WebViewClient() {
                    private var injected = false

                    override fun shouldOverrideUrlLoading(v: WebView, request: WebResourceRequest) =
                        request.url.scheme !in setOf("http", "https")

                    override fun shouldInterceptRequest(v: WebView, request: WebResourceRequest): WebResourceResponse? {
                        val host = request.url.host.orEmpty()
                        val path = request.url.path.orEmpty().lowercase()
                        val skip = trackers.any { host == it || host.endsWith(".$it") } ||
                            videos.any { path.endsWith(it) }
                        return if (skip) WebResourceResponse("text/plain", "utf-8", "".byteInputStream()) else null
                    }

                    override fun onReceivedError(v: WebView, request: WebResourceRequest, error: WebResourceError) {
                        if (request.isForMainFrame) finish(null)
                    }

                    override fun onPageFinished(v: WebView, url: String) {
                        if (injected || url == "about:blank") return
                        injected = true
                        v.evaluateJavascript(code, null)
                    }
                }
                web.loadUrl(product.url)
            }
        }
    } finally {
        view?.destroy()
    }
}

private fun exactly(size: Int) =
    android.view.View.MeasureSpec.makeMeasureSpec(size, android.view.View.MeasureSpec.EXACTLY)

/** What every page is loaded with, seen or not. */
@SuppressLint("SetJavaScriptEnabled")
fun WebView.prepare() {
    settings.javaScriptEnabled = true
    settings.domStorageEnabled = true
    settings.useWideViewPort = true
    settings.loadWithOverviewMode = true
    settings.allowFileAccess = false
    settings.allowContentAccess = false
    settings.userAgentString =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/136.0.0.0 Mobile Safari/537.36"
}

/** Changes the products; false if it could not be saved. */
fun editProducts(context: Context, change: (List<Product>) -> List<Product>): Boolean =
    context.store.update { data: AppData -> data.copy(products = change(data.products)) }

/** The ones being checked right now, for the screens. */
val checking = MutableStateFlow<Set<String>>(emptySet())

/** One page at a time, whether a screen or the schedule asked. */
private val oneAtATime = Mutex()
private val scope = MainScope()

suspend fun check(context: Context, id: String) {
    checking.update { it + id }
    try {
        oneAtATime.withLock {
            val product = context.store.data.value.products.firstOrNull { it.id == id } ?: return
            val reading = readPage(context, product)
            var result: Checked? = null
            // On the product as it is now, which may have been edited while the page loaded.
            val saved = editProducts(context) { all ->
                all.map {
                    if (it.id != id) it
                    else applied(it, reading, System.currentTimeMillis()).also { r -> result = r }.product
                }
            }
            val done = result ?: return
            if (!saved) return
            done.alert?.let { announcePrice(context, done.product, product.price, it) }
            if (done.product.pending != null) confirmSoon(context, id)
        }
    } finally {
        checking.update { it - id }
    }
}

/** Carries on if the screen that asked is left. */
fun checkNow(context: Context, ids: List<String>) {
    val app = context.applicationContext
    checking.update { it + ids }
    scope.launch { ids.forEach { check(app, it) } }
}

private val online = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

fun scheduleChecks(context: Context, hours: Int) {
    WorkManager.getInstance(context).enqueueUniquePeriodicWork(
        "prices",
        ExistingPeriodicWorkPolicy.UPDATE,
        PeriodicWorkRequestBuilder<PriceWorker>(hours.toLong(), TimeUnit.HOURS).setConstraints(online).build(),
    )
}

private fun confirmSoon(context: Context, id: String) {
    WorkManager.getInstance(context).enqueueUniqueWork(
        "price-confirm-$id",
        ExistingWorkPolicy.KEEP,
        OneTimeWorkRequestBuilder<PriceWorker>()
            .setInitialDelay(10, TimeUnit.MINUTES)
            .setInputData(workDataOf(ID to id))
            .setConstraints(online)
            .build(),
    )
}

class PriceWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val one = inputData.getString(ID)
        // Longest unchecked first: Android stops a job after ten minutes, and the rest go next time.
        val ids = if (one != null) listOf(one) else applicationContext.store.data.value.products
            .filterNot { it.paused }
            .sortedBy { it.checkedAt ?: 0 }
            .map { it.id }
        ids.forEach { check(applicationContext, it) }
        return Result.success()
    }
}

private fun announcePrice(context: Context, product: Product, old: Double, alert: Alert) {
    val now = money(product.price, product.currency)
    val text = when (alert) {
        Alert.TARGET -> "Target reached: $now"
        Alert.DROP -> "Down to $now from ${money(old, product.currency)}"
        Alert.RISE -> "Up to $now from ${money(old, product.currency)}"
        Alert.BACK -> "Back in stock at $now"
    }
    val open = PendingIntent.getActivity(
        context, 0,
        Intent(context, ArsenalActivity::class.java)
            // The data keeps one product's notification from opening another.
            .setData(Uri.parse("arsenal://product/${product.id}"))
            .putExtra(EXTRA_SCREEN, Screen.Product(product.id).key)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
    val notification = Notification.Builder(context, PRICES)
        .setSmallIcon(R.drawable.ic_pointer)
        .setContentTitle(product.name)
        .setContentText(text)
        .setContentIntent(open)
        .setAutoCancel(true)
        .build()
    context.getSystemService(NotificationManager::class.java).notify(product.id, 0, notification)
}
