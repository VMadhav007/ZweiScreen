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

    @Test fun nativeShortcutsAndMonitorPresets() {
        assertEquals(listOf(1,2,3,4), listOf("Open Music","Open Clock","Open Media","Open Monitor").map(::shortcutKind))
        assertEquals(listOf(0,1,2,3), listOf("Open Clock","Stopwatch","Alarm","Pomodoro").map(::clockTab))
        assertEquals(-1, presetIndex("FPS1"))
        assertEquals(-1, presetIndex("Monitor: unknown"))
        assertEquals(listOf("standard","fps1","fps2","racing","rts","game1","game2","custom"),
            listOf("Standard","FPS1","FPS2","Racing","RTS","Game 1","Game 2","Custom FPS2")
                .map { monitorModes[presetIndex("Monitor: $it")] })
    }

    @Test fun albumSwipeDirectionsAndDeadZone() {
        assertEquals("Next", musicSwipe(60f, 50f))
        assertEquals("Previous", musicSwipe(-60f, 50f))
        assertEquals(null, musicSwipe(10f, 50f))
    }

    @Test fun clockAndCustomInk() {
        for ((i, name) in listOf("World map","Analog","Flip","Seconds Ring","Kubeon").withIndex()) {
            val prefs = clockPreferences(JSONObject("""{"face":"$name","color":"#09ae84",
                "military":true,"seconds":false,"brightness":65}"""))
            assertEquals((i+1).toString(), prefs["face"])
            assertEquals("0.65", prefs["brightness"])
            assertEquals("#09ae84", prefs["ink"])
            assertEquals("false", prefs["seconds"])
        }
        assertEquals(null, hexInk("Mint"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectOverflow() { parseLayout(JSONObject(layout.replace("\"x\":4", "\"x\":5"))) }
}
