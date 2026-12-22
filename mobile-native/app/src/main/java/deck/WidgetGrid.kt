package deck

import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import org.json.JSONObject

data class DeckPage(val kind: Int, val name: String, val tiles: List<DeckTile>,
                    val dock: List<String>? = null)
data class DeckTile(val x: Float, val y: Float, val w: Float, val h: Float,
                    val action: String, val label: String, val color: String, val rotation: Int = 0)

// Coordinates are in cells, with two decimal places for free placement.
private fun JSONObject.coordinate(key: String): Float {
    val value = (get(key) as Number).toDouble()
    require(value in 0.0..8.0 && (value * 100).roundToInt() / 100.0 == value)
    return value.toFloat()
}

fun parseLayout(data: JSONObject): List<DeckPage> {
    require(data.getInt("version") == 1)
    return data.rows("pages").filter { it.getBoolean("visible") }.map { page ->
        val kind = (nativePages + "Grid").indexOf(page.getString("type"))
        require(kind >= 0)
        val tiles = page.rows("tiles").map {
            val tile = DeckTile(it.coordinate("x"), it.coordinate("y"), it.coordinate("w"), it.coordinate("h"),
                it.getString("action"), it.getString("label"), it.getString("color"), if (it.has("rotation")) it.get("rotation") as Int else 0)
            require(tile.rotation in listOf(0, 90, 180, 270))
            require(tile.w >= .5f && tile.h >= .5f && tile.x + tile.w <= 8f && tile.y + tile.h <= 4f)
            tile
        }
        require(tiles.size <= 32)
        val dock = page.optJSONArray("dock")?.let { slots ->
            require(kind == 0 && slots.length() in 1..256)
            List(slots.length()) { slots.getString(it) }
        }
        DeckPage(kind, page.getString("name"), tiles.filter { it.action.isNotEmpty() }, dock)
    }.also { require(it.size in 1..8) }
}

internal fun kubeonTime(hour: Int, minute: Int, military: Boolean) =
    two(if (military) hour else (hour + 11) % 12 + 1) + ":" + two(minute)

internal val transport = listOf("Previous", "Play / Pause", "Next")
private val readOnly = listOf("Date", "CPU", "RAM")

internal val clockActions = listOf("Open Clock", "Stopwatch", "Alarm", "Pomodoro")
internal fun clockTab(action: String) = clockActions.indexOf(action).coerceAtLeast(0)
internal fun shortcutKind(action: String) = when (action) {
    "Open Music" -> 1
    "Time", in clockActions -> 2
    "Open Media" -> 3
    "Open Monitor" -> 4
    else -> -1
}
internal fun presetIndex(action: String) =
    if (action.startsWith("Monitor: ")) monitorNames.indexOf(action.removePrefix("Monitor: ")) else -1

// Measure in the content orientation. The frame and grid coordinates stay fixed.
private fun Modifier.rotateContent(degrees: Int) = layout { measurable, bounds ->
    val sideways = degrees % 180 != 0
    val w = bounds.maxWidth
    val h = bounds.maxHeight
    val child = measurable.measure(if (sideways) Constraints.fixed(h, w) else bounds)
    layout(w, h) {
        child.placeWithLayer((w - child.width) / 2, (h - child.height) / 2) {
            rotationZ = degrees.toFloat()
        }
    }
}

@Composable
fun WidgetGrid(tiles: List<DeckTile>, open: (String) -> Unit) {
    val vm = VM.current
    val bridge = Link.current
    val metrics = feed("/metrics", 2000, tiles.any { it.action in listOf("CPU", "RAM") }).data
    val media = feed("/media", 1500, tiles.any { it.action in transport || it.action == "Now playing" || it.action == "Open Music" }).data
    val monitor = feed("/monitor", 3500, !vm.busy && tiles.any { presetIndex(it.action) >= 0 })
    val active = Active.current
    val now by produceState(ZonedDateTime.now(), active, tiles) {
        while (active && tiles.any { it.action == "Time" || it.action == "Date" }) {
            value = ZonedDateTime.now()
            delay((60L - value.second) * 1000 - value.nano / 1000000)
        }
    }
    BoxWithConstraints(M.fillMaxSize().padding(10.dp)) {
        // Transpose both origins and spans so a saved layout never overlaps in portrait.
        val portrait = maxHeight > maxWidth
        val cellW = maxWidth / (if (portrait) 4 else 8)
        val cellH = maxHeight / (if (portrait) 8 else 4)
        if (tiles.isEmpty()) Txt("Add widgets in the PC editor", m = M.align(Alignment.Center))
        for (source in tiles) key(source.x, source.y, source.action) {
            val tile = if (portrait) source.copy(x = source.y, y = source.x, w = source.h, h = source.w)
                else source
            val sideways = tile.rotation % 180 != 0
            val contentWidth = if (sideways) tile.h else tile.w
            val contentHeight = if (sideways) cellW * tile.w else cellH * tile.h
            val action = tile.action
            val playing = media.s("status") == "Playing"
            val value = when (action) {
                "Date" -> now.format(DateTimeFormatter.ofPattern(if (contentWidth <= 1f) "d MMM" else "EEE d MMM"))
                "CPU" -> if (metrics.isNull("cpu")) "—" else "${metrics.n("cpu").roundToInt()}%"
                "RAM" -> if (metrics.n("memoryTotal") > 0)
                    "${(100 * metrics.n("memoryUsed") / metrics.n("memoryTotal")).roundToInt()}%" else "—"
                else -> ""
            }
            val preset = presetIndex(action)
            val chosen = preset >= 0 && monitor.data.s("mode") == monitorModes[preset]
            val control = transport.indexOf(action)
            val enabled = when {
                preset >= 0 -> monitor.data.length() > 0
                control >= 0 -> media.optBoolean(listOf("previous", "toggle", "next")[control])
                else -> true
            }
            val customInk = hexInk(tile.color)
            val ink = when {
                !enabled -> Dark.edge
                customInk != null -> customInk
                chosen -> Dark.red
                tile.color == "Blue" -> Color(0xff78acff)
                tile.color == "Gold" -> Color(0xffffc665)
                tile.color == "Coral" -> Color(0xffff8276)
                tile.color == "Mint" -> Color(0xff56d6ad)
                action == "Spotify" -> Color(0xff1ed760)
                action == "Crunchyroll" -> Color(0xffff782b)
                (tile.x.toInt() + tile.y.toInt()) % 2 == 0 -> Dark.red
                else -> Dark.muted
            }
            val icon = when (action) {
                "Previous" -> "skip-back"
                "Next" -> "skip-forward"
                "Play / Pause" -> if (playing) "pause" else "play"
                "Open Music" -> "music"
                "Open Clock" -> "clock"
                "Alarm" -> "bell"
                "Stopwatch" -> "stopwatch"
                "Pomodoro" -> "hourglass"
                "Open Media" -> "play"
                "Media library" -> "folder"
                "Open Monitor" -> "monitor"
                else -> monitorSymbols.getOrNull(preset) ?: shortcuts[action] ?: "grid"
            }
            val bounds = M.offset(cellW * tile.x, cellH * tile.y)
                .size(cellW * tile.w, cellH * tile.h).padding(2.dp)
                .then(if (action == "Time") M.clipToBounds() else M.frame(Color.Black, C.line, clipContent = true))
                .rotateContent(tile.rotation)
            if (action == "Now playing" || action == "Open Music") {
                Box(bounds) {
                    AlbumTile(media, ink, tile.label, action == "Open Music", vm.busy) { command ->
                        if (command == "Open Music") open(command)
                        else vm.send(bridge, "/media", listOf("action" to command,
                            "player" to media.s("player"), "track" to media.s("track")))
                    }
                }
            } else if (action == "Media") {
                Box(bounds) { MediaTile(fit = source.w == 2f && source.h == 3f) { open("Media library") } }
            } else if (action == "Time") {
                val prefs = Pref.current
                val custom = hexInk(prefs["ink"])
                val index = if (custom != null) -1 else prefs["ink"]?.toIntOrNull() ?: 0
                val accent = custom ?: if (index == 13) C.red else inks.getOrElse(index) { C.text }
                val color = clockColor(index, accent)
                val time = kubeonTime(now.hour, now.minute, prefs["military"] == "true")
                Box(bounds.clickable(onClickLabel = "Open clock settings") { open("Time") }
                    .alpha(clockAlpha(prefs["brightness"]?.toFloatOrNull() ?: 1f))
                    .semantics { contentDescription = "Time $time" }) {
                    TimeWidgetDigits(time, color)
                }
            } else Box(
                bounds.clickable(enabled = enabled && !vm.busy && action !in readOnly) {
                    when {
                        shortcutKind(action) >= 0 || action == "Media library" -> open(action)
                        preset >= 0 -> if (!chosen || preset == 0) vm.send(bridge, "/monitor",
                            listOf("action" to "mode", "value" to monitorModes[preset]))
                        control >= 0 -> {
                            val command = listOf("Previous", if (playing) "Pause" else "Play", "Next")[control]
                            vm.send(bridge, "/media", listOf("action" to command,
                                "player" to media.s("player"), "track" to media.s("track")))
                        }
                        else -> vm.send(bridge, "/launch", listOf("app" to action, "action" to "open"))
                    }
                }, Alignment.Center
            ) {
                Texture()
                Column(M.padding(horizontal = 5.dp), Arrangement.spacedBy(3.dp),
                    Alignment.CenterHorizontally) {
                    if (value.isEmpty()) Icon(icon, (contentHeight.value - 40).toInt().coerceIn(14, 38), ink)
                    else Txt(value, if (tile.w > 1 && tile.h > 1) 30 else 17, ink)
                    Txt(tile.label.ifBlank { action.removePrefix("Monitor: ").removePrefix("Open ") },
                        if (contentWidth <= 1f) 12 else 14, if (enabled) Dark.text else Dark.muted)
                    if (chosen) Spacer(M.size(24.dp, 3.dp).background(Dark.red))
                }
            }
        }
        val message = vm.feedback.ifBlank { monitor.error }
        if (message.isNotBlank()) Txt(message, 11, m = M.align(Alignment.BottomCenter).background(C.panel))
    }
}
