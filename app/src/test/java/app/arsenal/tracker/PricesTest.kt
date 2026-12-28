package app.arsenal.tracker

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PricesTest {
    private val product = Product("1", "Thing", "https://www.amazon.co.uk/x", "GBP", price = 1000.0)
    private val now = 1_000_000_000L
    private fun read(price: String, currency: String = "GBP", score: Int = 90, stock: String = "", oracle: String = "") =
        Reading(price, "dom", currency, score = score, availability = stock, oraclePrice = oracle)

    @Test fun parsesPrices() {
        assertEquals(125999.0, parsePrice("£125,999.00")!!, 0.0)
        assertEquals(1299.99, parsePrice("1.299,99 €")!!, 0.0)
        assertEquals(1290.0, parsePrice("CHF 1'290.00")!!, 0.0)
        assertEquals(499.0, parsePrice("Was £999 £499")!!, 0.0)
        assertEquals(799.0, parsePrice("Rs. 799 (20% off)")!!, 0.0)
        assertNull(parsePrice("out of stock"))
    }

    @Test fun findsTheLinkInSharedText() {
        assertEquals("https://amzn.in/d/abc", firstUrl("Look at this https://amzn.in/d/abc."))
        assertEquals("https://www.flipkart.com/p", firstUrl("www.flipkart.com/p"))
        assertNull(firstUrl("javascript:alert(1)"))
        assertNull(firstUrl("nothing here"))
    }

    @Test fun dropCommitsAndAlerts() {
        val after = applied(product, read("£900"), now)
        assertEquals(900.0, after.product.price, 0.0)
        assertEquals(Alert.DROP, after.alert)
        assertEquals(listOf(PricePoint(now, 900.0)), after.product.history)
    }

    @Test fun targetBeatsDrop() =
        assertEquals(Alert.TARGET, applied(product.copy(target = 950.0), read("£900"), now).alert)

    @Test fun riseOnlyWhenAsked() {
        assertNull(applied(product, read("£1100"), now).alert)
        assertEquals(Alert.RISE, applied(product.copy(notifyRise = true), read("£1100"), now).alert)
    }

    @Test fun hugeDropWaitsForASecondReading() {
        val first = applied(product, read("£100"), now)
        assertEquals(1000.0, first.product.price, 0.0)
        assertEquals(100.0, first.product.pending!!, 0.0)
        assertNull(first.alert)
        val second = applied(first.product, read("£100"), now + 600_000)
        assertEquals(100.0, second.product.price, 0.0)
        assertEquals(Alert.DROP, second.alert)
        assertNull(second.product.pending)
    }

    @Test fun weakReadingAgainstStructuredDataIsIgnored() {
        val after = applied(product, read("£700", score = 40, oracle = "1000"), now)
        assertEquals(1000.0, after.product.price, 0.0)
        assertNull(after.product.pending)
    }

    @Test fun stockComingBackAlerts() {
        val gone = applied(product, read("£1000", stock = "OUT_OF_STOCK"), now)
        assertEquals(true, gone.product.outOfStock)
        assertEquals(Alert.BACK, applied(gone.product, read("£1000", stock = "IN_STOCK"), now + 1).alert)
    }

    @Test fun soldOutWithoutAPriceKeepsTheOldOne() {
        val after = applied(product, read("", stock = "OUT_OF_STOCK"), now)
        assertEquals(1000.0, after.product.price, 0.0)
        assertEquals(true, after.product.outOfStock)
        assertNull(after.product.error)
    }

    @Test fun missingPriceIsAnError() {
        val after = applied(product, null, now)
        assertEquals("The page did not load.", after.product.error)
        assertEquals(1000.0, after.product.price, 0.0)
    }

    @Test fun otherCurrencySwitchesWithoutAlerting() {
        val after = applied(product, read("$900", currency = "USD"), now)
        assertEquals("USD", after.product.currency)
        assertNull(after.alert)
        assertEquals(1, after.product.history.size)
    }

    @Test fun aCheckReplacesAWrongPicture() {
        val logo = product.copy(image = "https://x.com/logo.png")
        val after = applied(logo, read("£1000").copy(image = "https://x.com/kettle.jpg"), now)
        assertEquals("https://x.com/kettle.jpg", after.product.image)
        assertEquals("https://x.com/logo.png", applied(logo, read("£1000"), now).product.image)
    }

    @Test fun guessesTheCurrency() {
        assertEquals("GBP", currencyOf("£ 499", "https://x.com"))
        assertEquals("GBP", currencyOf("499", "https://x.com"))
        assertEquals("GBP", currencyOf("499", "https://www.amazon.co.uk/p"))
        assertEquals("USD", currencyOf("$4", "https://x.com"))
    }
}
