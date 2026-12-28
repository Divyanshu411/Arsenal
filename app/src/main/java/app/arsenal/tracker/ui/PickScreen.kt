package app.arsenal.tracker.ui

import android.content.ClipboardManager
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import app.arsenal.Screen
import app.arsenal.design.R as DesignR
import app.arsenal.store
import app.arsenal.tracker.PricePoint
import app.arsenal.tracker.Product
import app.arsenal.tracker.currencyOf
import app.arsenal.tracker.editProducts
import app.arsenal.tracker.firstUrl
import app.arsenal.tracker.money
import app.arsenal.tracker.parsePrice
import app.arsenal.tracker.plainScript
import app.arsenal.tracker.withHelpers
import app.arsenal.tracker.prepare
import app.arsenal.tracker.script
import app.arsenal.tracker.trackerJson
import app.arsenal.ui.Arsenal
import app.arsenal.ui.Field
import app.arsenal.ui.InkButton
import app.arsenal.ui.InkDialog
import app.arsenal.ui.Label
import app.arsenal.ui.Page
import app.arsenal.ui.paper
import java.util.UUID
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** Amazon's own title first: a hidden heading of theirs otherwise passes for one. */
private const val TITLE = "var t = document.querySelector('#productTitle, #title');" +
    "return (t && t.textContent.trim().replace(/\\s+/g, ' ')) || tuExtractPageMetadata().title;"

private class Picked(val config: String, val price: Double, val currency: String)

private fun JsonObject.text(key: String) = get(key)?.jsonPrimitive?.contentOrNull.orEmpty()

private fun picked(config: String, url: String): Picked? = runCatching {
    val tree = trackerJson.parseToJsonElement(config).jsonObject
    val shown = tree.text("originalPriceText")
    val price = parsePrice(tree.text("price")) ?: parsePrice(shown) ?: return null
    val code = tree["contextElements"]?.jsonObject?.text("currencyCode").orEmpty()
    Picked(config, price, code.takeIf { it.length == 3 } ?: currencyOf(shown, url))
}.getOrNull()

/** The result of a script that returns a string, unwrapped from its JSON quotes. */
private fun WebView.ask(code: String, answer: (String) -> Unit) = evaluateJavascript(code) { raw ->
    answer(runCatching { trackerJson.parseToJsonElement(raw).jsonPrimitive.contentOrNull }.getOrNull().orEmpty())
}

/** The shop's page: tapping a price on it starts tracking that price. */
@Composable
fun PickScreen(link: String?, productId: String?, onOpen: (Screen) -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val old = remember { context.store.data.value.products.firstOrNull { it.id == productId } }
    var url by rememberSaveable { mutableStateOf(old?.url ?: link?.let(::firstUrl)) }
    val address = url
    if (address == null) {
        LinkPage { url = it }
        return
    }

    var desktop by rememberSaveable { mutableStateOf(old?.desktop ?: false) }
    var web by remember { mutableStateOf<WebView?>(null) }
    var picked by remember { mutableStateOf<Picked?>(null) }
    var name by rememberSaveable { mutableStateOf(old?.name.orEmpty()) }
    var target by rememberSaveable { mutableStateOf(old?.target?.let(::plainNumber).orEmpty()) }
    var image by remember { mutableStateOf(old?.image) }
    var canGoBack by remember { mutableStateOf(false) }
    // Back walks the shop's pages before it leaves them.
    BackHandler(enabled = canGoBack) { web?.goBack() }

    Column(Modifier.fillMaxSize().paper().safeDrawingPadding().imePadding()) {
        Label("Tap the price", Modifier.padding(16.dp))
        AndroidView(
            factory = {
                WebView(it).apply {
                    prepare(desktop)
                    addJavascriptInterface(
                        object {
                            @JavascriptInterface
                            fun onPriceSelected(config: String) {
                                post {
                                    val found = picked(config, getUrl().orEmpty()) ?: return@post
                                    picked = found
                                    evaluateJavascript(plainScript(context, "image_extractor")) {
                                        ask("(window.__trackupCandidateImages__ || [])[0] || ''") { src ->
                                            if (src.startsWith("http")) image = src
                                        }
                                    }
                                    if (old == null) ask(withHelpers(context, TITLE)) {
                                        name = it.ifBlank { getTitle().orEmpty() }.trim().take(120)
                                    }
                                }
                            }
                        },
                        "PriceTracker",
                    )
                    webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest) =
                            request.url.scheme !in setOf("http", "https")

                        override fun doUpdateVisitedHistory(view: WebView, url: String, isReload: Boolean) {
                            canGoBack = view.canGoBack()
                        }

                        override fun onPageFinished(view: WebView, url: String) {
                            view.evaluateJavascript(script(context, "tap_picker"), null)
                        }
                    }
                    loadUrl(address)
                    web = this
                }
            },
            modifier = Modifier.weight(1f).fillMaxWidth().clipToBounds(),
            onRelease = { it.destroy() },
        )
        Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(Arsenal.gap)) {
            InkButton(
                "Close pop-ups",
                {
                    web?.evaluateJavascript(plainScript(context, "popup_dismisser"), null)
                },
                Modifier.weight(1f), color = Arsenal.colors.surface, icon = DesignR.drawable.ic_ui_close,
            )
            InkButton(
                if (desktop) "Phone site" else "Desktop site",
                {
                    desktop = !desktop
                    web?.prepare(desktop)
                    web?.reload()
                },
                Modifier.weight(1f), color = Arsenal.colors.surface, icon = DesignR.drawable.ic_ui_refresh,
            )
        }
    }

    picked?.let { found ->
        InkDialog("Track this price?", "Track", {
            picked = null
            val now = System.currentTimeMillis()
            val product = (old ?: Product(UUID.randomUUID().toString(), "", address)).copy(
                name = name.trim().ifEmpty { "Product" },
                url = web?.url?.takeIf { it.startsWith("http") } ?: address,
                currency = found.currency,
                price = found.price,
                config = found.config,
                image = image,
                target = target.toDoubleOrNull(),
                desktop = desktop,
                checkedAt = now,
                error = null,
                pending = null,
                pendingAt = null,
                outOfStock = false,
                history = old?.history.orEmpty().takeIf { old?.currency == found.currency }.orEmpty() +
                    PricePoint(now, found.price),
            )
            val saved = editProducts(context) { all ->
                if (old == null) all + product else all.map { if (it.id == product.id) product else it }
            }
            if (saved) {
                onBack()
                if (old == null) onOpen(Screen.Product(product.id))
            } else {
                Toast.makeText(context, "Could not save", Toast.LENGTH_LONG).show()
            }
        }, { picked = null }) {
            Column(verticalArrangement = Arrangement.spacedBy(Arsenal.gap)) {
                Text(money(found.price, found.currency), style = MaterialTheme.typography.headlineMedium)
                Field(name, { name = it }, "Name")
                Field(target, { target = amount(it) }, "Target price", link = true)
            }
        }
    }
}

@Composable
private fun LinkPage(onLink: (String) -> Unit) {
    val context = LocalContext.current
    var typed by rememberSaveable { mutableStateOf("") }
    var wrong by rememberSaveable { mutableStateOf(false) }
    fun open(text: String) {
        val found = firstUrl(text) ?: firstUrl("https://${text.trim()}")?.takeIf { ' ' !in text.trim() }
        if (found == null) wrong = true else onLink(found)
    }
    Page("Track a price") {
        Field(typed, { typed = it; wrong = false }, "Product link", link = true)
        InkButton(
            "Paste",
            {
                val clip = context.getSystemService(ClipboardManager::class.java).primaryClip
                typed = clip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                wrong = false
            },
            Modifier.fillMaxWidth(), color = Arsenal.colors.surface, icon = DesignR.drawable.ic_ui_copy,
        )
        if (wrong) Label("That is not a link")
        InkButton("Open", { open(typed) }, Modifier.fillMaxWidth(), icon = DesignR.drawable.ic_ui_next)
    }
}
