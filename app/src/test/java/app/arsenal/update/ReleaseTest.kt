package app.arsenal.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReleaseTest {
    private val json = """{"tag_name":"v107","name":"Arsenal 2.7","assets":[
        {"name":"notes.txt","browser_download_url":"https://example.test/notes.txt"},
        {"name":"arsenal.apk","browser_download_url":"https://example.test/arsenal.apk"}]}"""

    @Test
    fun `a newer release gives its apk`() {
        assertEquals(Release(107, "https://example.test/arsenal.apk"), newerRelease(json, installed = 106))
    }

    @Test
    fun `the installed or an older release is ignored`() {
        assertNull(newerRelease(json, installed = 107))
        assertNull(newerRelease(json, installed = 108))
    }

    @Test
    fun `a release without a number or an apk is ignored`() {
        assertNull(newerRelease("""{"tag_name":"nightly","assets":[]}""", installed = 1))
        assertNull(newerRelease("""{"tag_name":"v9","assets":[]}""", installed = 1))
    }
}
