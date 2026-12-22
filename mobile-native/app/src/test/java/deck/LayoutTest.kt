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

    @Test fun dockKeepsOrderAndBlankSlots() {
        val data = JSONObject("""{"version":1,"pages":[{"type":"Dock","name":"Apps",
            "visible":true,"tiles":[],"dock":["Browser","","Play / Pause","Open Clock"]}]}""")
        assertEquals(listOf("Browser", "", "Play / Pause", "Open Clock"), parseLayout(data).single().dock)
        data.getJSONArray("pages").getJSONObject(0).remove("dock")
        assertEquals(null, parseLayout(data).single().dock)
    }

    @Test fun nativeShortcutsAndMonitorPresets() {
        assertEquals(2, shortcutKind("Time"))
        assertEquals(0, clockTab("Time"))
        assertEquals(listOf(1,2,3,4), listOf("Open Music","Open Clock","Open Media","Open Monitor").map(::shortcutKind))
        assertEquals(listOf(0,1,2,3), listOf("Open Clock","Stopwatch","Alarm","Pomodoro").map(::clockTab))
        assertEquals(-1, presetIndex("FPS1"))
        assertEquals(-1, presetIndex("Monitor: unknown"))
        assertEquals(listOf("standard","fps1","fps2","racing","rts","game1","game2","custom"),
            listOf("Standard","FPS1","FPS2","Racing","RTS","Game 1","Game 2","Custom FPS2")
                .map { monitorModes[presetIndex("Monitor: $it")] })
    }

    @Test fun albumSwipeDirectionsAndDeadZone() {
        assertEquals("Next", musicSwipe(-60f, 50f))
        assertEquals("Previous", musicSwipe(60f, 50f))
        assertEquals(null, musicSwipe(10f, 50f))
    }

    @Test fun kubeonTimeFormats() {
        assertEquals("12:05", kubeonTime(0, 5, false))
        assertEquals("00:05", kubeonTime(0, 5, true))
        assertEquals("01:42", kubeonTime(13, 42, false))
        assertEquals("13:42", kubeonTime(13, 42, true))
    }

    @Test fun colorOnlyKeepsPhoneClockSettings() {
        assertEquals(mapOf("ink" to "#13abef"), clockPreferences(JSONObject("""{"color":"#13abef"}""")))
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

    @Test fun gridScalesUniformlyAboveDock() {
        for (travel in listOf(0f, 30f, 60f, 90f, 120f)) {
            val scale = gridScale(720f, travel)
            val center = 360f - travel / 2
            assertEquals(0f, center - 360f * scale, .001f)
            assertEquals(720f - travel, center + 360f * scale, .001f)
        }
        assertEquals(1f, gridScale(720f, 0f), .001f)
        assertEquals(5f / 6f, gridScale(720f, 120f), .001f)
    }

    @Test fun freePlacementKeepsFractionsAndSkipsEmptyFrames() {
        val data = JSONObject(layout)
        val tiles = data.getJSONArray("pages").getJSONObject(2).getJSONArray("tiles")
        val tile = tiles.getJSONObject(0).put("x", 6.25).put("y", 1.9).put("w", 1.75).put("h", 2.1)
        tiles.put(JSONObject(tile.toString()).put("x", 0).put("action", ""))
        val saved = parseLayout(data).last().tiles.single()
        assertEquals(6.25f, saved.x, .001f)
        assertEquals(2.1f, saved.h, .001f)
        tile.put("x", 6.26)
        assertEquals(true, runCatching { parseLayout(data) }.isFailure)
    }

    @Test fun rotatedEdgeTile() {
        val data = JSONObject(layout)
        val tile = data.getJSONArray("pages").getJSONObject(2).getJSONArray("tiles").getJSONObject(0)
        tile.put("x", 6).put("y", 2).put("rotation", 270)
        assertEquals(270, parseLayout(data).last().tiles.single().rotation)
        tile.put("rotation", 45)
        assertEquals(true, runCatching { parseLayout(data) }.isFailure)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectOverflow() { parseLayout(JSONObject(layout.replace("\"x\":4", "\"x\":7"))) }
}
