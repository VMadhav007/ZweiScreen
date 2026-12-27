package deck

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class WidgetStyleTest {
    @Test fun faceCyclesAndWeather() {
        assertEquals("spin", nextFace(musicFaces, "case", 1))
        assertEquals("cassette_4", nextFace(musicFaces, "vinyl", 1))
        assertEquals("cassette_7", nextFace(musicFaces, "case", -1))
        assertEquals("classic", nextFace(calendarFaces, "weekday", 1))
        assertEquals(Weather(-3, 71, "7:45"), weatherData(JSONObject("""{"current":{"temperature_2m":-3.2,"weather_code":71},"daily":{"sunrise":["2026-12-23T07:45"]}}""")))
        for (day in java.time.DayOfWeek.values()) assertEquals(day.name.lowercase(), weekdayLines(day.name.lowercase()).joinToString(""))
    }
    @Test fun fullRoundnessFitsBothOrientations() {
        for ((w,h) in listOf(210f to 178f, 178f to 210f)) {
            val circle = frameSize(w,h,true,50f)
            assertEquals(circle.width, circle.height, 0f)
            assertEquals(178f, circle.width, 0f)
            val pill = frameSize(w,h,false,50f)
            val radius = frameCorner(pill,50f)
            assertEquals(89f, radius.x, 0f)
            assertEquals(89f, radius.y, 0f)
            assertEquals(pill, frameSize(w,h,true,0f))
        }
    }

    @Test fun independentMusicFaces() {
        val page = parseLayout(JSONObject("""{"version":1,"pages":[{"type":"Grid","visible":true,"name":"Mix",
          "tiles":[{"action":"Now playing","label":"","color":"Dock","x":0,"y":0,"w":2,"h":2},
          {"action":"Open Music","label":"","color":"Dock","x":2,"y":0,"w":2,"h":2,"musicFace":"case"},
          {"action":"Now playing","label":"","color":"Dock","x":4,"y":0,"w":2,"h":2,"musicFace":"vinyl"}]}]}""")).single()
        assertEquals(listOf("case", "case", "vinyl"), page.tiles.map { it.musicFace })
    }

    @Test fun navigationSymbolsParse() {
        val icons = JSONObject(java.io.File("src/main/assets/navigation.json").readText())
        assertEquals(233, icons.length())
        assertTrue(icons.has("Website · GitHub"))
        for (i in 1..100) assertTrue(icons.has("Star " + i.toString().padStart(3, '0')))
        for (i in 7..66) assertTrue(icons.has("Shape " + i.toString().padStart(2, '0')))
        icons.keys().forEach { key ->
            val path = androidx.compose.ui.graphics.vector.PathParser().parsePathString(icons.getString(key))
            assertTrue(key, path.toNodes().isNotEmpty())
        }
    }

    @Test fun independentFramesAndCrops() {
        val data = JSONObject("""{"version":1,"pages":[{"type":"Grid","visible":true,"name":"Mix",
          "navIcon":"Bloom","tiles":[
           {"action":"Media","label":"","color":"Dock","x":0,"y":0,"w":2,"h":2,"radius":50,
            "border":4,"borderColor":"#11CCAA","widgetId":"first","crops":{"photo":{"zoom":2}}},
           {"action":"Media","label":"","color":"Dock","x":2,"y":0,"w":2,"h":2}]}]}""")
        val page = parseLayout(data).single()
        assertEquals("Bloom", page.navIcon)
        val (a,b) = page.tiles
        assertEquals(50f, a.radius, 0f)
        assertEquals(4f, a.border, 0f)
        assertEquals("#11CCAA", a.borderColor)
        assertEquals(2, JSONObject(a.crops).getJSONObject("photo").getInt("zoom"))
        assertEquals("{}", b.crops)
        assertNotEquals(a.widgetId,b.widgetId)
    }
}
