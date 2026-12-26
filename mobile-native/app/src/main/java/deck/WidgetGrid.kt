package deck

import androidx.compose.foundation.border
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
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
                    val dock: List<String>? = null, val navIcon: String = "")
data class DeckTile(val x: Float, val y: Float, val w: Float, val h: Float,
                    val action: String, val label: String, val color: String, val rotation: Int = 0,
                    val widgetId: String = "", val crops: String = "{}",
                    val radius: Float = -1f, val border: Float = 0f, val borderColor: String = "#FFFFFF",
                    val musicFace: String = "case", val calendarFace: String = "classic")

// A square cell span need not be square in pixels. Ease it into an inscribed
// circle as the corners round, without changing its saved grid footprint.
internal fun frameSize(width: Float, height: Float, square: Boolean, radius: Float): Size {
    if (!square || radius <= 0f) return Size(width, height)
    val short = minOf(width, height)
    val remaining = 1f - radius / 50f
    return Size(short + (width - short) * remaining, short + (height - short) * remaining)
}

internal fun frameCorner(size: Size, radius: Float) =
    CornerRadius(size.minDimension * radius / 100f)

// Mask the finished tile once. Stacking clips on the artwork and its border
// can expose the black backing along the antialiased edge.
private fun Modifier.widgetFrame(radius: Float, width: Float, edge: Color, fill: Color): Modifier {
    if (radius <= 0f) return clipToBounds().background(fill)
        .then(if (width > 0) M.border(width.dp, edge) else M)
    return graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        .drawWithCache {
            val rect = Rect(Offset.Zero, size)
            val outline = Path().apply {
                addRoundRect(RoundRect(rect, frameCorner(size, radius)))
            }
            val outside = Path().apply {
                fillType = PathFillType.EvenOdd
                addRect(rect)
                addPath(outline)
            }
            val stroke = Stroke(width.dp.toPx() * 2f)
            onDrawWithContent {
                if (fill != Color.Transparent) drawRect(fill)
                drawContent()
                if (width > 0f) drawPath(outline, edge, style = stroke)
                drawPath(outside, Color.Black, blendMode = BlendMode.Clear)
            }
        }
}

// Coordinates are in cells, with two decimal places for free placement.
private fun JSONObject.coordinate(key: String): Float {
    val value = (get(key) as Number).toDouble()
    require(value in 0.0..8.0 && (value * 100).roundToInt() / 100.0 == value)
    return value.toFloat()
}

fun parseLayout(data: JSONObject): List<DeckPage> {
    require(data.getInt("version") == 1)
    return data.rows("pages").mapIndexedNotNull { pageIndex, page ->
        if (!page.getBoolean("visible")) return@mapIndexedNotNull null
        val kind = (nativePages + "Grid").indexOf(page.getString("type"))
        require(kind >= 0)
        val tiles = page.rows("tiles").mapIndexed { tileIndex, it ->
            val tile = DeckTile(it.coordinate("x"), it.coordinate("y"), it.coordinate("w"), it.coordinate("h"),
                it.getString("action"), it.getString("label"), it.getString("color"), if (it.has("rotation")) it.get("rotation") as Int else 0,
                it.optString("widgetId", "legacy_${pageIndex}_$tileIndex"),
                it.optJSONObject("crops")?.toString() ?: "{}",
                it.optDouble("radius", -1.0).toFloat().coerceIn(-1f, 50f), it.optDouble("border", 0.0).toFloat().coerceIn(0f, 12f),
                it.optString("borderColor", "#FFFFFF"), it.optString("musicFace", "case"),
                it.optString("calendarFace", "classic"))
            require(tile.rotation in listOf(0, 90, 180, 270))
            require(tile.w >= .5f && tile.h >= .5f && tile.x + tile.w <= 8f && tile.y + tile.h <= 4f)
            tile
        }
        require(tiles.size <= 32)
        val dock = page.optJSONArray("dock")?.let { slots ->
            require(kind == 0 && slots.length() in 1..256)
            List(slots.length()) { slots.getString(it) }
        }
        DeckPage(kind, page.getString("name"), tiles.filter { it.action.isNotEmpty() }, dock, page.optString("navIcon"))
    }.also { require(it.size in 1..8) }
}

internal fun kubeonTime(hour: Int, minute: Int, military: Boolean) =
    two(if (military) hour else (hour + 11) % 12 + 1) + ":" + two(minute)

internal val transport = listOf("Previous", "Play / Pause", "Next")
private val readOnly = listOf("Date", "CPU", "RAM")

internal val clockActions = listOf("Open Clock", "Stopwatch", "Alarm", "Pomodoro")
internal fun clockTab(action: String) = clockActions.indexOf(action).coerceAtLeast(0)
internal fun shortcutKind(action: String) = when (action) {
    "Open Music", "Lyrics" -> 1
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
fun WidgetGrid(tiles: List<DeckTile>, open: (String) -> Unit, pickMedia: (DeckTile) -> Unit) {
    val vm = VM.current
    val bridge = Link.current
    val metrics = feed("/metrics", 2000, tiles.any { it.action in listOf("CPU", "RAM") }).data
    val reading = feed("/media", 1500, tiles.any { it.action == "PC volume" || it.action in transport || it.action == "Now playing" || it.action == "Open Music" })
    val media = reading.data
    val backlight = feed("/brightness", 2500, tiles.any { it.action == "PC brightness" })
    val monitor = feed("/monitor", 3500, !vm.busy && tiles.any { presetIndex(it.action) >= 0 })
    val palette = C
    val needsRadios = tiles.any { palette.radioTile(it.action) }
    val custom = tiles.any { it.action !in shortcuts && it.action !in transport &&
        it.action !in readOnly && it.action !in listOf("Media", "Now playing", "Media library", "PC volume", "PC brightness") &&
        shortcutKind(it.action) < 0 && presetIndex(it.action) < 0 }
    val radios = feed(if (needsRadios) "/connection?radios=1" else "/connection",
        if (needsRadios) 2500 else 3500, needsRadios || custom)
        .data.rows("shortcuts").associateBy { it.s("label") }
    val active = Active.current
    val prefs = Pref.current
    fun faceKey(t: DeckTile) = "widgetFace.${t.widgetId}.${t.action}"
    fun selected(t: DeckTile, initial: String, choices: List<String>): String {
        val saved = prefs[faceKey(t)]?.removePrefix("$initial:")
        return saved?.takeIf { it in choices } ?: initial
    }
    val weather = widgetWeather(tiles.any { it.action in listOf("Date", "Time") &&
        selected(it, it.calendarFace, calendarFaces) in listOf("blocks","circuit","blue","coral") })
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
        for ((index, source) in tiles.withIndex()) key(source.x, source.y, source.action) {
            val tile = if (portrait) source.copy(x = source.y, y = source.x, w = source.h, h = source.w)
                else source
            val sideways = tile.rotation % 180 != 0
            val contentWidth = if (sideways) tile.h else tile.w
            val contentHeight = if (sideways) cellW * tile.w else cellH * tile.h
            val action = tile.action
            val music = action == "Now playing" || action == "Open Music"
            val calendar = action == "Time" || action == "Date"
            val choices = if (music) musicFaces else calendarFaces
            val initial = if (music) tile.musicFace else tile.calendarFace
            val face = selected(tile, initial, choices)
            val cycle = if (music || calendar) faceSwipe { step ->
                vm.save(faceKey(tile) to (initial + ":" + nextFace(choices, face, step)))
            } else M
            val playing = media.s("status") == "Playing"
            val value = when (action) {
                "Date" -> now.format(DateTimeFormatter.ofPattern(if (contentWidth <= 1f) "d MMM" else "EEE d MMM"))
                "CPU" -> if (metrics.isNull("cpu")) "—" else "${metrics.n("cpu").roundToInt()}%"
                "RAM" -> if (metrics.n("memoryTotal") > 0)
                    "${(100 * metrics.n("memoryUsed") / metrics.n("memoryTotal")).roundToInt()}%" else "—"
                else -> ""
            }
            val preset = presetIndex(action)
            val radioOn = C.radioTile(action) && radios[action]?.optBoolean("enabled") == true
            val chosen = preset >= 0 && monitor.data.s("mode") == monitorModes[preset]
            val control = transport.indexOf(action)
            val enabled = when {
                preset >= 0 -> monitor.data.length() > 0
                control >= 0 -> media.optBoolean(listOf("previous", "toggle", "next")[control])
                else -> true
            }
            val customInk = hexInk(tile.color)
            val ink = when {
                !enabled -> hardware.edge
                radioOn -> C.pop
                customInk != null -> customInk
                chosen && C.modern -> C.tileInk(true)
                chosen -> hardware.red
                tile.color == "Blue" -> Color(0xff78acff)
                tile.color == "Gold" -> Color(0xffffc665)
                tile.color == "Coral" -> Color(0xffff8276)
                tile.color == "Mint" -> Color(0xff56d6ad)
                C.modern -> C.tileInk()
                C.cut && action == "Spotify" -> Color(0xff008f48)
                C.cut -> C.text
                action == "Spotify" -> Color(0xff1ed760)
                action == "Crunchyroll" -> Color(0xffff782b)
                (tile.x.toInt() + tile.y.toInt()) % 2 == 0 -> Dark.red
                else -> Dark.muted
            }
            val icon = when (action) {
                "Previous" -> "skip-back"
                "Next" -> "skip-forward"
                "Play / Pause" -> if (playing) "pause" else "play"
                "Lyrics" -> "lyrics"
                "Open Music" -> "music"
                "Open Clock" -> "clock"
                "Alarm" -> "bell"
                "Stopwatch" -> "stopwatch"
                "Pomodoro" -> "hourglass"
                "Open Media" -> "play"
                "Media library" -> "folder"
                "Open Monitor" -> "monitor"
                else -> radios[action]?.s("icon").orEmpty().ifBlank {
                    if (radios[action]?.optBoolean("website") == true) "globe"
                    else monitorSymbols.getOrNull(preset) ?: shortcuts[action] ?: "grid"
                }
            }
            val mediaTile = action == "Now playing" || action == "Open Music" || action == "Media"
            val fill = when {
                !C.styled || mediaTile -> Color.Black
                radioOn -> radioFill
                C.modern -> C.tile(index, chosen)
                chosen -> mint
                else -> C.panel
            }
            val slider = action == "PC brightness" || action == "PC volume"
            val frame = when {
                slider -> M
                tile.radius >= 0 || tile.border > 0 -> {
                    M.widgetFrame(tile.radius, tile.border, hexInk(tile.borderColor) ?: Color.White,
                        if (action == "Time" || mediaTile) Color.Transparent else fill)
                }
                action == "Time" -> M.clipToBounds()
                else -> M.frame(fill, C.line, clipContent = true, folded = !mediaTile, index = index)
            }
            val slotW = cellW * tile.w
            val slotH = cellH * tile.h
            val extent = frameSize(slotW.value, slotH.value, tile.w == tile.h, tile.radius)
            val bounds = M.offset(cellW * tile.x + (slotW - extent.width.dp) / 2,
                cellH * tile.y + (slotH - extent.height.dp) / 2)
                .size(extent.width.dp, extent.height.dp).padding(2.dp)
                .then(frame)
                .then(cycle)
                .rotateContent(if (slider) 0 else tile.rotation)
            if (slider) {
                val volume = action == "PC volume"
                val level = when {
                    volume && media.isNull("outputVolume") -> null
                    volume && media.optBoolean("outputMuted") -> 0f
                    volume -> media.n("outputVolume").toFloat()
                    backlight.data.isNull("brightness") -> null
                    else -> backlight.data.n("brightness").toFloat()
                }
                Box(bounds) {
                    PcSlider(volume, level, customInk ?: Color(0xffc1cfeb)) { value ->
                        if (volume) vm.send(bridge, "/media", listOf("action" to "output-volume", "value" to value.toString()))
                        else vm.send(bridge, "/brightness", listOf("value" to value.toString()))
                    }
                }
            } else if (action == "Now playing" || action == "Open Music") {
                Box(bounds) {
                    AlbumTile(reading, face, if (C.modern && customInk == null) C.pop else ink, tile.label, action == "Open Music", vm.busy) { command ->
                        if (command == "Open Music") open(command)
                        else vm.send(bridge, "/media", listOf("action" to command,
                            "player" to media.s("player"), "track" to media.s("track")))
                    }
                }
            } else if (action == "Media") {
                Box(bounds) { MediaTile(tile, fit = source.w == 2f && source.h == 3f) { pickMedia(tile) } }
            } else if (calendar && face != "classic") {
                val time = kubeonTime(now.hour, now.minute, prefs["military"] == "true")
                Box(bounds.padding(tile.border.dp).semantics {
                    contentDescription = "$face · ${now.toLocalDate()} · $time"
                }.then(if (action == "Time") M.clickable { open("Time") } else M)) {
                    CalendarArtwork(face, now, time, weather)
                }
            } else if (action == "Time") {
                val custom = hexInk(prefs["ink"])
                val index = if (custom != null) -1 else prefs["ink"]?.toIntOrNull() ?: 0
                val accent = custom ?: if (index == 13) C.red else inks.getOrElse(index) { C.text }
                val color = clockColor(index, accent)
                val time = kubeonTime(now.hour, now.minute, prefs["military"] == "true")
                Box(bounds.clickable(onClickLabel = "Open clock settings") { open("Time") }
                    .alpha(clockAlpha(prefs["brightness"]?.toFloatOrNull() ?: 1f))
                    .semantics { contentDescription = "Time $time" }) {
                    val inset = tile.radius.coerceAtLeast(0f) * .00295f
                    Box(M.fillMaxSize().padding(tile.border.dp).padding(
                        horizontal = extent.width.dp * inset, vertical = extent.height.dp * inset)) {
                        TimeWidgetDigits(time, color)
                    }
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
                if (C.modern && value.isEmpty()) {
                    TileContent(index, tile.label.ifBlank { action.removePrefix("Monitor: ").removePrefix("Open ") },
                        icon, ink, if (radioOn) Color.White else if (enabled) C.tileInk(chosen) else C.tileInk(chosen).copy(.55f),
                        (contentHeight.value - 32).toInt().coerceIn(14, 38), 14, chosen || radioOn)
                } else Column(M.padding(horizontal = 5.dp), Arrangement.spacedBy(3.dp),
                    Alignment.CenterHorizontally) {
                    if (value.isEmpty()) Icon(icon, (contentHeight.value - 40).toInt().coerceIn(14, 38), ink)
                    else Txt(value, if (tile.w > 1 && tile.h > 1) 30 else 17, ink)
                    Txt(tile.label.ifBlank { action.removePrefix("Monitor: ").removePrefix("Open ") },
                        if (contentWidth <= 1f) 12 else 14, if (C.modern) C.tileInk(chosen) else if (enabled) hardware.text else hardware.muted)
                    if (chosen) Spacer(M.size(24.dp, 3.dp).background(hardware.red))
                }
            }
        }
        val message = vm.feedback.ifBlank { monitor.error.ifBlank { backlight.error } }
        if (message.isNotBlank()) Txt(message, 11, m = M.align(Alignment.BottomCenter).background(C.panel))
    }
}
