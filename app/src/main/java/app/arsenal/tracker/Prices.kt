// Price rules ported from TrackUp (github.com/bbohra667/trackup, Apache-2.0).
package app.arsenal.tracker

import java.net.URI
import java.text.NumberFormat
import java.util.Currency
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlinx.serialization.Serializable

@Serializable
data class PricePoint(val at: Long, val price: Double)

/** [config] is the JSON the page scripts use to find the price again. */
@Serializable
data class Product(
    val id: String,
    val name: String,
    val url: String,
    val currency: String = "GBP",
    val price: Double = 0.0,
    val config: String = "",
    val image: String? = null,
    val target: Double? = null,
    val notifyRise: Boolean = false,
    val paused: Boolean = false,
    val outOfStock: Boolean = false,
    /** A suspicious reading that a second one has to agree with. */
    val pending: Double? = null,
    val pendingAt: Long? = null,
    val checkedAt: Long? = null,
    val error: String? = null,
    /** One point for each change of price, oldest first. */
    val history: List<PricePoint> = emptyList(),
)

/** What the page script reports. */
@Serializable
data class Reading(
    val price: String = "",
    val source: String = "none",
    val currency: String = "",
    val symbol: String = "",
    val availability: String = "",
    val score: Int = -1,
    val oraclePrice: String = "",
    /** The shop's own product photo, where the page marks one. */
    val image: String = "",
)

enum class Alert { TARGET, DROP, RISE, BACK }

data class Checked(val product: Product, val alert: Alert? = null)

private const val HISTORY = 500
private const val TOLERANCE = 0.02
private const val SUSPICIOUS_DROP = 0.65
private const val LOW_SCORE = 50
private const val PENDING_MS = 72 * 3_600_000L

/** The longest come first, so that "A$" is not read as "$". */
val currencyTokens: List<String> = listOf(
    "USD", "US$", "$", "€", "EUR", "£", "GBP", "¥", "￥", "JPY", "CNY", "RMB", "元", "₹", "INR", "Rs.", "Rs",
    "PKR", "₨", "৳", "BDT", "Tk", "LKR", "NPR", "A$", "AU$", "AUD", "CA$", "C$", "CAD", "NZ$", "S$", "SGD",
    "HK$", "NT$", "CHF", "Fr.", "SEK", "NOK", "DKK", "kr", "₩", "KRW", "RM", "MYR", "฿", "THB", "Rp", "IDR",
    "₱", "PHP", "₫", "VND", "₺", "TRY", "₽", "RUB", "₴", "zł", "PLN", "Kč", "Ft", "lei", "R$", "Mex$", "AED",
    "د.إ", "SAR", "ر.س", "QAR", "KWD", "BHD", "OMR", "JOD", "₪", "ILS", "EGP", "E£", "ZAR", "R", "₦", "KSh",
    "₵", "GH₵", "MAD",
).sortedWith(compareByDescending<String> { it.length }.thenBy { it })

/** As a regular expression that reads the same in Kotlin and in the page. */
val currencyPattern: String = currencyTokens.joinToString("|") { token ->
    token.replace(Regex("""[\\^$.|?*+()\[\]{}/]""")) { "\\" + it.value }
}

private val currency = Regex(currencyPattern, RegexOption.IGNORE_CASE)
private val number = Regex(
    """\d{1,3}(?:['’]\d{3})+(?:[.,]\d{1,2})?""" +
        """|\d{1,3}(?:\.\d{3})+(?:,\d{1,2})?""" +
        """|\d{1,3}(?:,\d{2,3})+(?:\.\d{1,3})?""" +
        """|\d{1,3}(?:[\s\u00A0\u202F]\d{3})+(?:[.,]\d{1,2})?""" +
        """|\d+(?:[.,]\d{1,3})?""",
)
private val notAPrice = Regex(
    """^[\s\u00A0]*(?:%|percent\b|off\b|ratings?\b|reviews?\b|stars?\b|left\b|sold\b|bought\b""" +
        """|(?:/|per[\s\u00A0]+)(?:\d*[\s\u00A0]*)?(?:g|gm|gms|grams?|kg|mg|ml|l|ltr|litres?|liters?|oz|lbs?""" +
        """|count|ct|units?|items?|pcs?|pieces?|sheets?|wash(?:es)?|loads?|tablets?|capsules?|mo|months?|wk|week|yr|year)\b)""",
    RegexOption.IGNORE_CASE,
)
private val oldPrice = Regex(
    """(?:you\s+save|save|saving|discount|mrp|was|regular|list|crossed)\s*[:\-]?\s*(?:$currencyPattern)?\s*$""",
    RegexOption.IGNORE_CASE,
)
private val rating = Regex("""(?:rated|rating|out\s+of|emi\s+from)\s*$""", RegexOption.IGNORE_CASE)

/** The price in [raw]: one with a currency beside it, and not a crossed-out or saved amount. */
fun parsePrice(raw: String): Double? {
    val text = raw.trim()
    val found = number.findAll(text).mapNotNull { match ->
        val start = match.range.first
        val end = match.range.last + 1
        val prefix = text.substring(0, start)
        if (prefix.endsWith('-')) return@mapNotNull null
        // Part of a word or a model number, unless the letters are a currency.
        if (prefix.isNotEmpty() && (prefix.last().isLetterOrDigit() || prefix.last() == '.') &&
            !currency.containsMatchIn(prefix.takeLast(1)) &&
            !Regex("(?:$currencyPattern)$").containsMatchIn(prefix.takeLast(6))
        ) return@mapNotNull null
        val before = prefix.takeLast(28)
        val after = text.substring(end).take(28)
        if (notAPrice.containsMatchIn(after) || rating.containsMatchIn(before)) return@mapNotNull null
        val value = plain(match.value).toDoubleOrNull()?.takeIf { it > 0 } ?: return@mapNotNull null
        val marked = currency.containsMatchIn(prefix.takeLast(10)) || currency.containsMatchIn(after.take(8))
        Triple(value, marked, oldPrice.containsMatchIn(before))
    }.toList()
    return (found.firstOrNull { it.second && !it.third } ?: found.firstOrNull { !it.third } ?: found.firstOrNull())
        ?.first
}

/** "1.299,99" and "1,299.99" both as "1299.99". */
private fun plain(token: String): String {
    val s = token.filter { it.isDigit() || it == '.' || it == ',' }
    val dots = s.count { it == '.' }
    val commas = s.count { it == ',' }
    return when {
        dots > 0 && commas > 0 ->
            if (s.lastIndexOf(',') > s.lastIndexOf('.')) s.replace(".", "").replace(',', '.') else s.replace(",", "")
        commas > 1 -> s.replace(",", "")
        commas == 1 -> {
            val whole = s.substringBefore(',')
            val rest = s.substringAfter(',')
            if (rest.length == 3 && whole != "0") whole + rest else "$whole.$rest"
        }
        dots > 1 -> s.replace(".", "")
        else -> s
    }
}

private val symbols = listOf(
    "AU$" to "AUD", "CA$" to "CAD", "NZ$" to "NZD", "HK$" to "HKD", "SG$" to "SGD", "US$" to "USD",
    "A$" to "AUD", "C$" to "CAD", "S$" to "SGD", "R$" to "BRL", "₹" to "INR", "€" to "EUR", "£" to "GBP",
    "₩" to "KRW", "₽" to "RUB", "₫" to "VND", "₱" to "PHP", "฿" to "THB", "₦" to "NGN", "₪" to "ILS",
    "₺" to "TRY", "¥" to "JPY", "AED" to "AED", "CHF" to "CHF",
)
private val countries = mapOf(
    "in" to "INR", "uk" to "GBP", "de" to "EUR", "fr" to "EUR", "it" to "EUR", "es" to "EUR", "nl" to "EUR",
    "jp" to "JPY", "cn" to "CNY", "ca" to "CAD", "au" to "AUD", "sg" to "SGD", "ae" to "AED", "ch" to "CHF",
)
private fun hostOf(url: String) = runCatching { URI(url).host.orEmpty().lowercase() }.getOrDefault("")

/** From the symbol beside the price, else from where the shop is; pounds when neither says. */
fun currencyOf(text: String, url: String): String {
    val host = hostOf(url)
    symbols.firstOrNull { it.first in text }?.let { return it.second }
    if (Regex("""(?:^|\s)(?:Rs\.?|INR)(?=\s|\d)""", RegexOption.IGNORE_CASE).containsMatchIn(text)) return "INR"
    if ('$' in text) return "USD"
    return countries[host.substringAfterLast('.')] ?: "GBP"
}

fun money(value: Double, code: String): String = runCatching {
    NumberFormat.getCurrencyInstance(Locale.UK).apply {
        currency = Currency.getInstance(code)
        if (value % 1.0 == 0.0) {
            minimumFractionDigits = 0
            maximumFractionDigits = 0
        }
    }.format(value)
}.getOrElse { "$code $value" }

private val link = Regex("""https?://[^\s<>"`“”]+""", RegexOption.IGNORE_CASE)
private val bare = Regex("""(?<![^\s(])www\.[^\s<>"`“”]+""", RegexOption.IGNORE_CASE)

/** The first web address in [text], which is often a shop's whole share message. */
fun firstUrl(text: String): String? {
    val found = link.find(text)?.value ?: bare.find(text)?.value?.let { "https://$it" } ?: return null
    return found.trimEnd('.', ',', ';', ':', '!', '?', ')', ']', '\'').takeIf { '.' in hostOf(it) }
}

/** [product] after [reading]; null means the page gave nothing at all. */
fun applied(product: Product, reading: Reading?, now: Long): Checked {
    fun failed(why: String) = Checked(product.copy(checkedAt = now, error = why))
    if (reading == null) return failed("The page did not load.")
    if (reading.source == "challenge") return failed("The shop asked to prove you are human.")
    val gone = reading.availability == "OUT_OF_STOCK"
    val price = parsePrice(reading.price)
    if (price == null) {
        return if (gone) Checked(product.copy(outOfStock = true, checkedAt = now, error = null))
        else failed("The price was not found. Pick it again.")
    }
    val old = product.price
    val oracle = parsePrice(reading.oraclePrice)
    val read = product.copy(
        checkedAt = now, error = null,
        image = reading.image.takeIf { it.startsWith("http") } ?: product.image,
    )
    // The page's own product data still says the old price, and the reading is a weak one.
    if (old > 0 && oracle != null && reading.source == "dom" && reading.score < LOW_SCORE &&
        abs(oracle - old) / old <= TOLERANCE && abs(price - oracle) / oracle > TOLERANCE
    ) return Checked(read)

    val bigDrop = old > 0 && (old - price) / old >= SUSPICIOUS_DROP
    val weak = old > 0 && reading.score in 0 until LOW_SCORE && abs(price - old) / old > 0.001
    if (bigDrop || weak) {
        val oracleAgrees = oracle != null && abs(price - oracle) / oracle <= TOLERANCE
        val seenBefore = product.pending != null && now - (product.pendingAt ?: 0) <= PENDING_MS &&
            abs(price - product.pending) <= max(0.01, product.pending * TOLERANCE)
        if (!oracleAgrees && !seenBefore) return Checked(read.copy(pending = price, pendingAt = now))
    }

    val code = reading.currency.trim().uppercase().takeIf { it.length == 3 } ?: product.currency
    val changed = code != product.currency || abs(price - old) > 0.009
    val next = read.copy(
        price = price,
        currency = code,
        outOfStock = gone,
        pending = null,
        pendingAt = null,
        history = if (!changed && product.history.isNotEmpty()) product.history
        // Prices in the old currency would draw as nonsense beside the new ones.
        else (if (code == product.currency) product.history else emptyList())
            .plus(PricePoint(now, price)).takeLast(HISTORY),
    )
    // The same number in another currency is not a price change.
    if (code != product.currency || gone) return Checked(next)
    val target = product.target
    val alert = when {
        product.outOfStock -> Alert.BACK
        !changed || old <= 0 -> null
        target != null && price <= target && old > target -> Alert.TARGET
        price < old -> Alert.DROP
        product.notifyRise -> Alert.RISE
        else -> null
    }
    return Checked(next, alert)
}
