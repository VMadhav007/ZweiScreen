package deck

import okhttp3.FormBody
import org.junit.Assert.*
import org.junit.Test

class BridgeTest {
    @Test fun unchangedFeedReusesParsedDataWithoutHidingUpdates() {
        val decoder = FeedDecoder()
        val first = decoder.decode("""{"value":1}""")
        repeat(1000) { assertSame(first, decoder.decode("""{"value":1}""")) }
        val second = decoder.decode("""{"value":2}""")
        assertNotSame(first, second)
        assertEquals(2, second.getInt("value"))
        assertTrue(runCatching { decoder.decode("invalid") }.isFailure)
        assertSame(second, decoder.decode("""{"value":2}"""))
    }

    @Test
    fun usbOnly() {
        val r = Bridge().request("/connection")
        assertEquals("127.0.0.1", r.url.host)
        assertEquals("127.0.0.1:8765", r.header("Host"))
        assertEquals("app", r.header("X-PhoneDeck"))
        assertEquals("close", r.header("Connection"))
        assertEquals("keep-alive", Bridge().request("/mouse").header("Connection"))
        assertNull(r.header("X-PhoneDeck-Key"))
    }

    @Test
    fun repeated() {
        val body =
            Bridge().request("/mouse", listOf("event" to "move,1,2", "event" to "click,left")).body
                as FormBody
        assertEquals("click,left", body.value(1))
        assertEquals("event", body.name(0))
    }
}
