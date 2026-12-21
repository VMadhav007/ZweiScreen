package deck

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import org.json.JSONObject

data class DeckPage(val kind: Int, val name: String, val tiles: List<DeckTile>)
data class DeckTile(val x: Int, val y: Int, val w: Int, val h: Int,
                    val action: String, val label: String, val color: String)

fun parseLayout(data: JSONObject): List<DeckPage> {
    require(data.getInt("version") == 1)
    return data.rows("pages").filter { it.getBoolean("visible") }.map { page ->
        val kind = (nativePages + "Grid").indexOf(page.getString("type"))
        require(kind >= 0)
        val tiles = page.rows("tiles").map {
            val tile = DeckTile(it.getInt("x"), it.getInt("y"), it.getInt("w"), it.getInt("h"),
                it.getString("action"), it.getString("label"), it.getString("color"))
            require(tile.x in 0..5 && tile.y in 0..2 && tile.w in 1..(6-tile.x) && tile.h in 1..(3-tile.y))
            tile
        }
        require(tiles.size <= 18)
        DeckPage(kind, page.getString("name"), tiles)
    }.also { require(it.size in 1..8) }
}

private val transport = listOf("Previous", "Play / Pause", "Next")
private val readOnly = listOf("Time", "Date", "CPU", "RAM", "Now playing")

@Composable
fun WidgetGrid(tiles: List<DeckTile>) {
    val vm = VM.current
    val bridge = Link.current
    val metrics = feed("/metrics", 2000, tiles.any { it.action in listOf("CPU", "RAM") }).data
    val media = feed("/media", 1500, tiles.any { it.action in transport || it.action == "Now playing" }).data
    val active = Active.current
    val now by produceState(LocalDateTime.now(), active, tiles) {
        while (active && tiles.any { it.action == "Time" || it.action == "Date" }) {
            value = LocalDateTime.now()
            delay(1000)
        }
    }
    BoxWithConstraints(M.fillMaxSize().padding(horizontal = 18.dp, vertical = 42.dp)) {
        // Transpose both origins and spans so a saved layout never overlaps in portrait.
        val portrait = maxHeight > maxWidth
        val cellW = maxWidth / (if (portrait) 3 else 6)
        val cellH = maxHeight / (if (portrait) 6 else 3)
        if (tiles.isEmpty()) Txt("Add widgets in the PC editor", m = M.align(Alignment.Center))
        for (source in tiles) {
            val tile = if (portrait) source.copy(x = source.y, y = source.x, w = source.h, h = source.w)
                else source
            val action = tile.action
            val playing = media.s("status") == "Playing"
            val value = when (action) {
                "Time" -> now.format(DateTimeFormatter.ofPattern("HH:mm"))
                "Date" -> now.format(DateTimeFormatter.ofPattern("EEE d MMM"))
                "CPU" -> if (metrics.isNull("cpu")) "—" else "${metrics.n("cpu").roundToInt()}%"
                "RAM" -> if (metrics.n("memoryTotal") > 0)
                    "${(100 * metrics.n("memoryUsed") / metrics.n("memoryTotal")).roundToInt()}%" else "—"
                "Now playing" -> media.s("title").ifBlank { "—" }
                else -> ""
            }
            val accent = when (tile.color) {
                "Blue" -> Color(0xff78acff)
                "Gold" -> Color(0xffffc665)
                "Coral" -> Color(0xffff8276)
                else -> Color(0xff56d6ad)
            }
            val icon = when (action) {
                "Previous" -> "skip-back"
                "Next" -> "skip-forward"
                "Play / Pause" -> if (playing) "pause" else "play"
                else -> "grid"
            }
            val control = transport.indexOf(action)
            val enabled = control < 0 || media.optBoolean(listOf("previous", "toggle", "next")[control])
            Column(
                M.offset(cellW * tile.x, cellH * tile.y).size(cellW * tile.w, cellH * tile.h)
                    .padding(3.dp).frame(C.panel, accent)
                    .clickable(enabled = enabled && !vm.busy && action !in readOnly) {
                        if (control >= 0) {
                            val command = listOf("Previous", if (playing) "Pause" else "Play", "Next")[control]
                            vm.send(bridge, "/media", listOf("action" to command,
                                "player" to media.s("player"), "track" to media.s("track")))
                        } else vm.send(bridge, "/launch", listOf("app" to action, "action" to "open"))
                    }.padding(horizontal = 5.dp),
                Arrangement.spacedBy(3.dp, Alignment.CenterVertically), Alignment.CenterHorizontally
            ) {
                if (value.isEmpty()) Icon(icon, 20, if (enabled) accent else C.muted)
                else Txt(value, if (tile.w > 1 && tile.h > 1) 30 else 16, if (C == Light) C.text else accent)
                Txt(tile.label.ifBlank { action }, 12)
            }
        }
        if (vm.feedback.isNotBlank()) Txt(vm.feedback, 11, m = M.align(Alignment.BottomCenter).offset(y = 17.dp))
    }
}
