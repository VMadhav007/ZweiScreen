package deck

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test

class LayoutTest {
    private val layout = """{"version":1,"pages":[
        {"type":"Media","name":"Video","visible":true,"tiles":[]},
        {"type":"Dock","name":"Dock","visible":false,"tiles":[]},
        {"type":"Grid","name":"Desk","visible":true,"tiles":[
          {"action":"Time","label":"","color":"Gold","x":4,"y":0,"w":2,"h":2}
        ]}]}"""

    @Test fun nativeIdentitySurvivesReorder() {
        val pages = parseLayout(JSONObject(layout))
        assertEquals(listOf(3, 6), pages.map { it.kind })
        assertEquals("Time", pages.last().tiles.single().action)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectOverflow() { parseLayout(JSONObject(layout.replace("\"x\":4", "\"x\":5"))) }
}
