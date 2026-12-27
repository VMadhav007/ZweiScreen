package deck

import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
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
import androidx.compose.foundation.combinedClickable
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.stateDescription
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
                    val dock: List<String>? = null, val navIcon: String = "",
                    val dockBackgrounds: List<String> = emptyList())
data class DeckTile(val x: Float, val y: Float, val w: Float, val h: Float,
                    val action: String, val label: String, val color: String, val rotation: Int = 0,
                    val widgetId: String = "", val crops: String = "{}",
                    val radius: Float = -1f, val border: Float = 0f, val borderColor: String = "#FFFFFF",
                    val musicFace: String = "case", val calendarFace: String = "classic",
                    val widgetBackground: String = "default")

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
                it.optString("calendarFace", "classic"),
                widgetBackground(it.getString("action"), it.optString("widgetBackground", "default")))
            require(tile.rotation in listOf(0, 90, 180, 270))
            require(tile.w >= .5f && tile.h >= .5f && tile.x + tile.w <= 8f && tile.y + tile.h <= 4f)
            tile
        }
        require(tiles.size <= 32)
        val dock = page.optJSONArray("dock")?.let { slots ->
            require(kind == 0 && slots.length() in 1..256)
            List(slots.length()) { slots.getString(it) }
        }
        val backgrounds = page.optJSONArray("dockBackgrounds")?.let { keys ->
            require(dock != null && keys.length() == dock.size)
            List(keys.length()) { widgetBackground("Dock", keys.getString(it)) }
        }.orEmpty()
        DeckPage(kind, page.getString("name"), tiles.filter { it.action.isNotEmpty() },
            dock, page.optString("navIcon"), backgrounds)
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

internal fun isRadio(action: String) = action == "Wi-Fi" || action == "Bluetooth"

internal enum class RadioAction { Toggle, Scan, Settings, Unavailable }

internal fun radioAction(item: JSONObject?, hold: Boolean): RadioAction = when {
    item == null -> RadioAction.Unavailable
    !hold && item.optBoolean("available") -> RadioAction.Toggle
    item.s("picker").isNotBlank() -> RadioAction.Scan
    item.optBoolean("settingsAvailable") -> RadioAction.Settings
    else -> RadioAction.Unavailable
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun WidgetGrid(tiles: List<DeckTile>, open: (String) -> Unit, pickMedia: (DeckTile) -> Unit) {
    val vm = VM.current
    val bridge = Link.current
    val metrics = feed("/metrics", 2000, tiles.any { it.action in listOf("CPU", "RAM") }).data
    val reading = feed("/media", 1500, tiles.any { it.action == "Playback slider" || it.action == "PC volume" || it.action in transport || it.action == "Now playing" || it.action == "Open Music" })
    val media = reading.data
    val backlight = feed("/brightness", 2500, tiles.any { it.action == "PC brightness" })
    val monitor = feed("/monitor", 3500, !vm.busy && tiles.any { presetIndex(it.action) >= 0 })
    val needsRadios = tiles.any { isRadio(it.action) }
    val haptic = LocalHapticFeedback.current
    var devices by remember { mutableStateOf<JSONObject?>(null) }
    val custom = tiles.any { it.action !in shortcuts && it.action !in transport &&
        it.action !in readOnly && it.action !in listOf("Media", "Now playing", "Media library", "PC volume", "PC brightness", "Playback slider") &&
        shortcutKind(it.action) < 0 && presetIndex(it.action) < 0 }
    val connection = feed(if (needsRadios) "/connection?radios=1" else "/connection",
        if (needsRadios) 2500 else 3500, needsRadios || custom)
    val radios = remember(connection.data) {
        connection.data.rows("shortcuts").associateBy { it.s("label") }
    }
    fun launch(name: String, action: String = "open") {
        vm.send(bridge, "/launch", listOf("app" to name, "action" to action))
    }
    fun radioPress(name: String, hold: Boolean) {
        val item = radios[name]
        when (radioAction(item, hold)) {
            RadioAction.Toggle -> launch(name)
            RadioAction.Scan -> devices = item
            RadioAction.Settings -> launch(name, "settings")
            RadioAction.Unavailable -> vm.feedback = connection.error.ifBlank { "$name is unavailable on the desktop" }
        }
    }
    val active = Active.current
    val prefs = Pref.current
    val library = remember(prefs["mediaItems"]) { files(prefs, "media") }
    val plan = remember(tiles, library, prefs) { mediaPlan(tiles, library, prefs) }
    LaunchedEffect(active, plan.missing) {
        if (active && plan.missing.isNotEmpty()) vm.save(*plan.missing.toTypedArray())
    }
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
        val sources = sharedArtwork(plan.sources, active)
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
            val radio = isRadio(action)
            val state = if (radio) radios[action]?.takeUnless { it.isNull("enabled") }?.optBoolean("enabled") else null
            val radioOn = state == true
            val radioOptions = radio && radioAction(radios[action], true) != RadioAction.Unavailable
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
                radioOn -> Dark.red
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
                    if (action !in radios && preset < 0) cachedShortcutIcon(action)
                    else if (radios[action]?.optBoolean("website") == true) "globe"
                    else monitorSymbols.getOrNull(preset) ?: shortcuts[action] ?: "grid"
                }
            }
            val mediaTile = action == "Now playing" || action == "Open Music" || action == "Media"
            val fill = when {
                music && face in cassettes -> Color.Transparent
                !C.styled || mediaTile -> Color.Black
                C.modern || C.style == AppTheme.Orange -> C.tile(index, chosen)
                chosen -> mint
                else -> C.panel
            }
            val playback = action == "Playback slider"
            val slider = playback || action == "PC brightness" || action == "PC volume"
            val styledControl = !slider && tile.widgetBackground != "default"
            val photo = widgetImage(widgetWallpapers[tile.widgetBackground], cellW * tile.w, cellH * tile.h)
            val frame = when {
                calendar -> M.clipToBounds()
                slider || styledControl -> {
                    val outline = if (slider && tile.radius < 0 && tile.border == 0f)
                        M.clip(CircleShape).border(1.dp, Color.White.copy(.16f), CircleShape)
                    else M.widgetFrame(tile.radius.coerceAtLeast(0f), tile.border,
                        hexInk(tile.borderColor) ?: Color.White, Color.Transparent)
                    outline.controlPattern(photo, slider)
                }
                action == "Media" && tile.radius > 0f -> {
                    // Clip moving frames directly instead of clearing an offscreen bitmap every frame.
                    val shape = remember(tile.radius) {
                        RoundedCornerShape(object : CornerSize {
                            override fun toPx(shapeSize: Size, density: androidx.compose.ui.unit.Density) =
                                frameCorner(shapeSize, tile.radius).x
                        })
                    }
                    val clip = M.clip(shape)
                    if (tile.border > 0f) clip.border(tile.border.dp, hexInk(tile.borderColor) ?: Color.White, shape)
                    else clip
                }
                tile.radius >= 0 || tile.border > 0 -> {
                    M.widgetFrame(tile.radius, tile.border, hexInk(tile.borderColor) ?: Color.White,
                        if (action == "Time" || mediaTile) Color.Transparent else fill)
                }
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
            if (playback) {
                Box(bounds) {
                    PlaybackSlider(reading, customInk ?: Color(0xffc1cfeb), vm.busy) { command, value ->
                        vm.send(bridge, "/media", listOf("action" to command, "value" to value,
                            "player" to media.s("player"), "track" to media.s("track")))
                    }
                }
            } else if (slider) {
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
                Box(bounds) { MediaTile(tile, library, sources, fit = source.w == 2f && source.h == 3f) { pickMedia(tile) } }
            } else if (calendar && face != "classic") {
                val time = kubeonTime(now.hour, now.minute, prefs["military"] == "true")
                Box(bounds.semantics {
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
                    Box(M.fillMaxSize().padding(
                        horizontal = extent.width.dp * inset, vertical = extent.height.dp * inset)) {
                        TimeWidgetDigits(time, color)
                    }
                }
            } else Box(
                if (radio) bounds.semantics {
                    stateDescription = when (state) { true -> "On"; false -> "Off"; null -> "Unknown" }
                }.combinedClickable(
                    enabled = !vm.busy,
                    onLongClickLabel = if (radioOptions) "Show $action options" else null,
                    onLongClick = if (radioOptions) ({
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        radioPress(action, true)
                    }) else null,
                    onClick = { radioPress(action, false) },
                ) else bounds.clickable(enabled = enabled && !vm.busy && action !in readOnly) {
                    when {
                        shortcutKind(action) >= 0 || action == "Media library" -> open(action)
                        preset >= 0 -> if (!chosen || preset == 0) vm.send(bridge, "/monitor",
                            listOf("action" to "mode", "value" to monitorModes[preset]))
                        control >= 0 -> {
                            val command = listOf("Previous", if (playing) "Pause" else "Play", "Next")[control]
                            vm.send(bridge, "/media", listOf("action" to command,
                                "player" to media.s("player"), "track" to media.s("track")))
                        }
                        else -> launch(action)
                    }
                }, Alignment.Center
            ) {
                val label = tile.label.ifBlank { action.removePrefix("Monitor: ").removePrefix("Open ") }
                if (!styledControl) Texture()
                if (styledControl) {
                    ControlContent(icon, value, label, if (radioOn) ink else customInk ?: controlColor(tile.widgetBackground),
                        chosen, enabled)
                } else if (C.modern && value.isEmpty()) {
                    TileContent(index, label,
                        icon, ink, if (radioOn) ink else if (enabled) C.tileInk(chosen) else C.tileInk(chosen).copy(.55f),
                        (contentHeight.value - 32).toInt().coerceIn(14, 38), 14, chosen, useIconInk = radioOn)
                } else Column(M.padding(horizontal = 5.dp), Arrangement.spacedBy(3.dp),
                    Alignment.CenterHorizontally) {
                    if (value.isEmpty()) Icon(icon, (contentHeight.value - 40).toInt().coerceIn(14, 38), ink)
                    else Txt(value, if (tile.w > 1 && tile.h > 1) 30 else 17, ink)
                    Txt(label, if (contentWidth <= 1f) 12 else 14,
                        if (radioOn) ink else if (C.modern) C.tileInk(chosen) else if (enabled) hardware.text else hardware.muted)
                    if (chosen) Spacer(M.size(24.dp, 3.dp).background(hardware.red))
                }
            }
        }
        // A failed poll can repeat indefinitely. Only a changed error or a new
        // failure after recovery should start another five-second notice.
        val error = monitor.error.ifBlank { backlight.error }
        var errorVisible by remember(error) { mutableStateOf(error.isNotBlank()) }
        LaunchedEffect(error) {
            if (error.isNotBlank()) {
                delay(NOTICE_DURATION_MS)
                errorVisible = false
            }
        }
        val message = vm.feedback.ifBlank { if (errorVisible) error else "" }
        if (message.isNotBlank()) Txt(message, 11, m = M.align(Alignment.BottomCenter).background(C.panel))
    }
    devices?.let { item ->
        Devices(item, { devices = null }) {
            devices = null
            launch(item.s("label"), "settings")
        }
    }
}
