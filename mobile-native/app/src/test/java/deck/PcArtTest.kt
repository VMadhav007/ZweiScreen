package deck

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class PcArtTest {
    private fun record() = JSONObject().put("id", "a".repeat(64)).put("name", "Clip.mp4")
        .put("size", 1024).put("mime", "video/mp4")
        .put("targets", JSONObject().put("background","one").put("media","two"))

    @Test fun sharedIdAndManualRefresh() {
        val item = pcFile(record())
        assertEquals(2, item.targets.size)
        assertTrue(item.id.startsWith("v"))
        assertEquals("1", Bridge().request("/layout").header("X-Zwei-Art"))
        assertNull(Bridge().request("/connection").header("X-Zwei-Art"))
    }

    @Test fun wallpaperReferencesAreStableAndPrivate() {
        assertEquals("plain", wallpaperKey(""))
        val hash = "b".repeat(64)
        assertEquals(hash, wallpaperKey("i${hash}_file.jpg"))
        val id = "v1234_my video.mp4"
        assertTrue(wallpaperKey(id).matches(Regex("[a-f0-9]{64}")))
        assertEquals(wallpaperKey(id), wallpaperKey(id))
        assertNotEquals(wallpaperKey(id), wallpaperKey("i1234_other.jpg"))
    }

    @Test fun rejectInvalidMetadata() {
        for ((key, value) in listOf("id" to "../file", "name" to "../art", "name" to "a|b",
                "size" to 0, "size" to 1073741825L))
            assertTrue(runCatching { pcFile(record().put(key,value)) }.isFailure)
    }
}
