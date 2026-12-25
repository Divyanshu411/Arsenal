package app.arsenal.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class HomeOrderTest {
    private val all = listOf("a", "b", "c", "d")

    @Test fun nothingSavedIsTheUsualOrder() = assertEquals(all, arranged(emptyList(), all))

    @Test fun savedOrderIsKept() = assertEquals(listOf("c", "a", "d", "b"), arranged(listOf("c", "a", "d", "b"), all))

    @Test fun newTilesGoLastAndGoneOnesDrop() =
        assertEquals(listOf("b", "a", "c", "d"), arranged(listOf("b", "gone", "a", "b"), all))

    @Test fun movingForwardAndBack() {
        assertEquals(listOf("b", "c", "a", "d"), moved(all, "a", "c"))
        assertEquals(listOf("d", "a", "b", "c"), moved(all, "d", "a"))
    }

    @Test fun movingOntoSomethingUnknownChangesNothing() = assertEquals(all, moved(all, "a", "header"))
}
