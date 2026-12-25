package app.arsenal.reminders

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class StoreTest {
    @get:Rule val tmp = TemporaryFolder()

    @Test fun savesAndReloads() {
        val f = tmp.newFile().also { it.delete() }
        Store(f).update { it.copy(medicines = listOf(Medicine("1", "Paracetamol", stock = 10))) }
        assertEquals("Paracetamol", Store(f).data.value.medicines.single().name)
    }

    @Test fun damagedFileIsNotOverwritten() {
        val f = tmp.newFile().apply { writeText("{not json") }
        val s = Store(f)
        assertTrue(s.damaged)
        s.update { it.copy(medicines = listOf(Medicine("1", "x"))) }
        assertEquals("{not json", f.readText())
    }

    @Test fun otherJsonIsRejected() {
        assertNull(decode("""{"foo":1}"""))
    }

    @Test fun badDateIsRejected() {
        assertNull(decode("""{"version":1,"medicines":[{"id":"1","name":"x","expiry":"soon"}]}"""))
    }

    @Test fun repeatSurvivesASaveAndLoad() {
        val s = Schedule(listOf(540), "2026-01-01T00:00", Repeat.Weekdays(setOf(1, 3)), "2026-02-01")
        val data = AppData(medicines = listOf(Medicine("1", "x", schedule = s)))
        assertEquals(data, decode(encode(data)))
    }
}

class StoreReplaceTest {
    @get:Rule val tmp = TemporaryFolder()

    @Test fun importWritesOverADamagedFile() {
        val f = tmp.newFile().apply { writeText("{not json") }
        val s = Store(f)
        s.replace(AppData(medicines = listOf(Medicine("1", "Paracetamol"))))
        assertEquals("Paracetamol", Store(f).data.value.medicines.single().name)
        assertTrue(!s.damaged)
    }
}
