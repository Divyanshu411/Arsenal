package app.arsenal.password

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GeneratorTest {
    private fun password(length: Int, chosen: Boolean = true, ignore: String = "", consider: String = "") =
        String(
            PasswordGenerator().generatePassword(
                length, chosen, chosen, chosen, false, false, false, chosen, false, false,
                consider, ignore, true, true,
            ),
        )

    @Test fun hasOneOfEachChosenKind() = repeat(200) {
        val p = password(8)
        assertEquals(8, p.length)
        assertTrue(p, p.any(Char::isUpperCase))
        assertTrue(p, p.any(Char::isLowerCase))
        assertTrue(p, p.any(Char::isDigit))
        assertTrue(p, p.any { !it.isLetterOrDigit() })
        assertTrue(p, p.none { it in "iI|lLoO01" })
    }

    @Test(expected = IllegalArgumentException::class)
    fun everythingExcludedIsAnError() {
        password(8, chosen = false, ignore = "x", consider = "x")
    }

    @Test fun wordCountSurvivesCaseChange() = repeat(500) {
        val words = String(PassphraseGenerator().generatePassphrase(5, "|", PassphraseGenerator.WordCase.TITLE_CASE))
            .split("|")
        assertEquals(5, words.size)
        assertTrue(words.toString(), words.all { it.first().isUpperCase() })
    }
}
