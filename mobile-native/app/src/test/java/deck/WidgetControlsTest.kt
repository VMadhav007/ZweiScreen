package deck

import androidx.compose.ui.unit.IntSize
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class WidgetControlsTest {
    @Test fun radiosUseDesktopCapabilities() {
        for ((label, picker) in listOf("Wi-Fi" to "wifi", "Bluetooth" to "bluetooth")) {
            assertTrue(isRadio(label))
            val item = JSONObject().put("label", label).put("picker", picker).put("available",true)
            for (enabled in listOf(true, false)) {
                item.put("enabled",enabled)
                assertEquals(RadioAction.Toggle, radioAction(item, false))
                assertEquals(RadioAction.Scan, radioAction(item, true))
            }
            item.put("available",false)
            assertEquals(RadioAction.Scan, radioAction(item, false))
            item.remove("picker")
            item.put("settingsAvailable",true)
            assertEquals(RadioAction.Settings, radioAction(item, true))
            assertEquals(RadioAction.Settings, radioAction(item, false))
        }
        assertFalse(isRadio("Browser"))
        assertEquals(RadioAction.Unavailable, radioAction(null, false))
    }

    @Test fun oldLayoutsAndFixedFacesRetainTheirDesign() {
        val page = parseLayout(JSONObject("""{"version":1,"pages":[{"type":"Grid","visible":true,"name":"Mix",
          "tiles":[{"action":"Bluetooth","label":"","color":"Dock","x":0,"y":0,"w":1,"h":1},
          {"action":"Wi-Fi","label":"","color":"Dock","x":1,"y":0,"w":1,"h":1,"widgetBackground":"haze"},
          {"action":"PC volume","label":"","color":"Dock","x":2,"y":0,"w":3,"h":1,"widgetBackground":"cherries"}]}]}""")).single()
        assertEquals(listOf("default","haze","cherries"),page.tiles.map { it.widgetBackground })
        assertEquals(19, widgetWallpapers.size)
        for (i in 3..7) assertEquals("bg$i", widgetBackground("CPU", "bg$i"))
        assertEquals("gingham",widgetBackground("CPU","gingham"))
        assertEquals("default",widgetBackground("Next","unknown"))
        for (name in listOf("Media", "Open Media", "Media library", "Now playing", "Open Music",
                "Time", "Date", "Open Clock")) assertEquals("default",widgetBackground(name,"haze"))
    }

    @Test fun dockBackgroundsFollowSlots() {
        val data = JSONObject("""{"version":1,"pages":[{"type":"Dock","name":"Dock","visible":true,"tiles":[],
            "dock":["Browser","","Browser"],"dockBackgrounds":["flight","default","cherries"]}]}""")
        assertEquals(listOf("flight","default","cherries"), parseLayout(data).single().dockBackgrounds)
        data.getJSONArray("pages").getJSONObject(0).remove("dockBackgrounds")
        assertTrue(parseLayout(data).single().dockBackgrounds.isEmpty())
    }

    @Test fun matchingMediaShareOnlyTheirSource() {
        val tiles = (0..4).map { DeckTile(it.toFloat(),0f,1f,1f,"Media","","Dock",widgetId = "id$it") }
        val library = listOf("v1", "i2", "v3")
        val prefs = mapOf("media" to "i2", "widgetMedia.id0" to "v1", "widgetMedia.id1" to "v3",
            "widgetMedia.id2" to "v1", "widgetMedia.id4" to "deleted")
        val plan = mediaPlan(tiles,library,prefs)
        assertEquals(setOf("v1","i2","v3"),plan.sources)
        assertEquals(listOf("widgetMedia.id3" to "i2","widgetMedia.id4" to "i2"),plan.missing)
        assertEquals(setOf("v1","v3"),mediaPlan(tiles.take(2),library,prefs).sources)
        val swiped = prefs + ("widgetMedia.id1" to "v1")
        assertEquals(setOf("v1"), mediaPlan(tiles.take(2),library,swiped).sources)
        assertTrue(mediaPlan(tiles.take(1),library,prefs).sources.isEmpty())
        assertTrue(mediaPlan(tiles,emptyList(),prefs).missing.isEmpty())
    }

    @Test fun mediaDecodeAccountsForFitCropZoomAndScreenLimit() {
        val original = IntSize(3840,2160)
        val frame = IntSize(320,360)
        assertEquals(IntSize(640,360),decodeSize(original,frame,false,1f,1920))
        assertEquals(IntSize(320,180),decodeSize(original,frame,true,1f,1920))
        assertEquals(IntSize(1280,720),decodeSize(original,frame,false,2f,1920))
        assertEquals(IntSize(1920,1080),decodeSize(original,frame,false,5f,1920))
        assertEquals(IntSize(1920,1080),decodeSize(original,IntSize.Zero,false,1f,1920))
        assertEquals(frame,decodeSize(frame,original,false,1f,1920))
    }
}
