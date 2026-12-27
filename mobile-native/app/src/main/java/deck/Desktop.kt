@file:OptIn(
    androidx.compose.foundation.ExperimentalFoundationApi::class,
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class,
)

package deck

import androidx.activity.compose.*
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.gestures.snapping.SnapPosition
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.pager.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.res.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.unit.*
import kotlin.math.*
import kotlinx.coroutines.*
import org.json.JSONObject

internal val shortcuts =
    mapOf(
        "Terminal" to "terminal",
        "VS Code" to "code",
        "Browser" to "globe",
        "Files" to "folder",
        "Spotify" to "spotify",
        "Discord" to "message-circle",
        "Snip" to "scissors",
        "Task Manager" to "tasks",
        "Mute" to "volume-x",
        "Screen Off" to "screen-off",
        "Lock" to "lock",
        "Settings" to "sliders",
        "Notepad" to "file-text",
        "TextEdit" to "edit-3",
        "Calculator" to "hash",
        "Wi-Fi" to "wifi",
        "Bluetooth" to "bluetooth",
        "Crunchyroll" to "crunchyroll",
        "JioHotstar" to "hotstar",
    )

@Composable
fun Texture(id: Int = R.drawable.dots, ink: Color = Dark.raised) {
    if (C.styled) return
    val image = ImageBitmap.imageResource(id)
    Spacer(
        M.fillMaxSize().padding(if (id == R.drawable.grille) 0.dp else 4.dp).drawWithCache {
            // Expo repeats the 3x3 tile in dp. The nodpi resource is in physical pixels.
            val shader = ImageShader(image, TileMode.Repeated, TileMode.Repeated)
            shader.setLocalMatrix(android.graphics.Matrix().apply { setScale(density, density) })
            val brush = ShaderBrush(shader)
            val tint = ColorFilter.tint(ink)
            onDrawBehind { drawRect(brush, colorFilter = tint) }
        }
    )
}

@Composable
fun Dock(slots: List<String>?, backgrounds: List<String>, reading: Reading, open: (String) -> Unit) {
    val vm = VM.current
    val b = Link.current
    val desktop = remember(reading.data) { reading.data.rows("shortcuts").associateBy { it.s("label") } }
    val items = slots ?: desktop.keys.ifEmpty { vm.shortcutAppearance.keys }.toList()
    val media = feed("/media", 1500, items.any { it in transport }).data
    val playing = media.s("status") == "Playing"
    var dialog by remember { mutableStateOf<JSONObject?>(null) }
    var pending by remember { mutableStateOf("") }
    val haptic = LocalHapticFeedback.current
    fun launch(name: String, action: String = "open") {
        pending = name
        vm.send(b, "/launch", listOf("app" to name, "action" to action))
    }
    val list = rememberLazyListState()
    val motion = Motion.current
    val glow = C.style == AppTheme.Glow
    BoxWithConstraints(M.widthIn(max = 920.dp).fillMaxSize().padding(14.dp, 36.dp)) {
        val cols = if (maxWidth >= 492.dp) 4 else if (glow) 2 else if (maxWidth >= 332.dp) 3 else 2
        val cellWidth = maxWidth / cols
        val rows = if (glow && cols == 4) 2 else 3
        val h = floor((maxHeight.value - 24 - 8 * (rows - 1)) / rows)
            .coerceIn(36f, if (glow) 220f else 112f).dp
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
            modifier = M.fillMaxSize(),
        ) {
            Row(
                M.fillMaxWidth().height(16.dp),
                Arrangement.spacedBy(8.dp, Alignment.End),
                Alignment.CenterVertically,
            ) {
                val err = reading.error != ""
                Spacer(
                    M.size(7.dp)
                        .background(
                            if (err) C.danger else if (desktop.isEmpty()) C.muted else C.green,
                            CircleShape,
                        )
                )
                Txt(
                    reading.error
                        .ifBlank {
                            vm.feedback.ifBlank {
                                if (desktop.isEmpty()) "Connecting to desktop"
                                else if (reading.data.s("platform") == "win32") "Windows connected"
                                else "Desktop connected"
                            }
                        }
                        .uppercase(),
                    11,
                    if (err) C.danger else C.muted,
                    tracking = .45f,
                )
            }
            LazyColumn(
                M.height(h * rows + 8.dp * (rows - 1)),
                state = list,
                flingBehavior = rememberSnapFlingBehavior(list, SnapPosition.Start),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                itemsIndexed(items.chunked(cols)) { rowIndex, row ->
                    Row(M.height(h).graphicsLayer {
                        if (motion) {
                            val info = list.layoutInfo
                            val item = info.visibleItemsInfo.firstOrNull { it.index == rowIndex }
                            if (item != null) {
                                val clipped = maxOf(0, -item.offset, item.offset + item.size - info.viewportEndOffset)
                                val fraction = (clipped / size.height).coerceIn(0f, 1f)
                                alpha = 1f - fraction * fraction
                                scaleX = 1f - .06f * fraction
                                scaleY = scaleX
                            }
                        }
                    }, Arrangement.spacedBy(8.dp)) {
                        row.forEachIndexed { column, name ->
                            if (name.isEmpty()) {
                                Spacer(M.weight(1f))
                                return@forEachIndexed
                            }
                            val item = desktop[name] ?: JSONObject()
                            val on = item.optBoolean("enabled")
                            val control = transport.indexOf(name)
                            val native = shortcutKind(name) >= 0 || name == "Media library"
                            val available = when {
                                native -> true
                                control >= 0 -> media.optBoolean(listOf("previous", "toggle", "next")[control])
                                else -> item.optBoolean("available")
                            }
                            val options = item.s("picker") != "" || item.optBoolean("settingsAvailable")
                            val i = rowIndex * cols + column
                            val radioOn = on && C.radioTile(name)
                            val background = backgrounds.getOrNull(i) ?: "default"
                            val patterned = background != "default"
                            val ink =
                                if (patterned) { if (on) Dark.red else controlColor(background) }
                                else if (on && C.style == AppTheme.Orange) C.red
                                else if (radioOn) C.pop else if (C.modern) C.tileInk(on) else if (C.cut) {
                                    if (name == "Spotify") Color(0xff008f48) else C.text
                                } else when (name) {
                                    "Spotify" -> Color(0xff1ed760)
                                    "Crunchyroll" -> Color(0xffff782b)
                                    else ->
                                        if (on) C.bg
                                        else if (
                                            item.isNull("enabled") &&
                                                name != "JioHotstar" &&
                                                (i / cols + i % cols) % 2 == 0
                                        )
                                            Dark.red
                                        else Dark.muted
                                }
                            Box(
                                M.weight(1f)
                                    .fillMaxHeight()
                                    .frame(
                                        if (radioOn) radioFill else if (C.styled) C.tile(i, on)
                                        else if (on) C.red else Color.Black,
                                        C.line, clipContent = patterned, folded = true, index = i,
                                    )
                                    .then(if (patterned) M.clipToBounds().controlPattern(widgetImage(widgetWallpapers[background], cellWidth, h), false) else M)
                                    .combinedClickable(
                                        enabled = !vm.busy,
                                        onLongClick =
                                            if (options)
                                                ({
                                                    haptic.performHapticFeedback(
                                                        HapticFeedbackType.LongPress
                                                    )
                                                    if (item.s("picker") != "") dialog = item
                                                    else launch(name, "settings")
                                                })
                                            else null,
                                    ) {
                                        when {
                                            !available && options -> {
                                                if (item.s("picker") != "") dialog = item
                                                else launch(name, "settings")
                                            }
                                            !available -> vm.feedback = "$name is unavailable on the desktop"
                                            name == "Lock" -> dialog = item
                                            native -> open(name)
                                            control >= 0 && available -> {
                                                val command = if (control != 1) name else if (playing) "Pause" else "Play"
                                                pending = name
                                                vm.send(b, "/media", listOf("action" to command,
                                                    "player" to media.s("player"), "track" to media.s("track")))
                                            }
                                            available -> launch(name)
                                        }
                                    },
                                Alignment.Center,
                            ) {
                                if (!patterned) Texture(ink = if (on) C.bg.copy(.25f) else Dark.raised)
                                val labelInk = when {
                                    patterned -> ink
                                    radioOn -> Color.White
                                    C.modern -> C.tileInk(on)
                                    on && !C.cut -> C.bg
                                    else -> hardware.text
                                }
                                TileContent(
                                    i, name + if (vm.busy && pending == name) "…" else "",
                                    when (name) {
                                        "Previous" -> "skip-back"
                                        "Next" -> "skip-forward"
                                        "Play / Pause" -> if (playing) "pause" else "play"
                                        "Open Music" -> "music"
                                        "Open Clock" -> "clock"
                                        "Stopwatch" -> "stopwatch"
                                        "Alarm" -> "bell"
                                        "Pomodoro" -> "hourglass"
                                        "Open Media" -> "play"
                                        "Media library" -> "folder"
                                        "Open Monitor" -> "monitor"
                                        else -> item.s("icon").ifBlank {
                                            if (name !in desktop) cachedShortcutIcon(name)
                                            else if (item.optBoolean("website")) "globe" else shortcuts[name] ?: "grid"
                                        }
                                    },
                                    if (available || options) ink else if (C.modern || patterned) ink.copy(.48f) else hardware.edge,
                                    labelInk.copy(alpha = if (available || options) 1f else .48f),
                                    (h.value - 36).toInt().coerceIn(14, 38),
                                    if (C.cut && h >= 60.dp) 19 else 14, on, useIconInk = patterned,
                                )
                            }
                        }
                        repeat(cols - row.size) { Spacer(M.weight(1f)) }
                    }
                }
            }
        }
    }
    dialog?.let { item ->
        if (item.s("label") == "Lock")
            Sheet("Lock the PC?", { dialog = null }) {
                Txt("Unlock it from the desktop to resume.")
                Key("Lock PC", "lock") {
                    dialog = null
                    launch("Lock")
                }
            }
        else
            Devices(item, { dialog = null }) {
                dialog = null
                launch(item.s("label"), "settings")
            }
    }
}

@Composable
fun Devices(item: JSONObject, close: () -> Unit, settings: () -> Unit) {
    val b = Link.current
    val kind = item.s("picker")
    var items by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var error by remember { mutableStateOf("") }
    var network by remember { mutableStateOf<JSONObject?>(null) }
    var password by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf("Scanning…") }
    val scope = rememberCoroutineScope()
    fun request(choice: JSONObject? = null) {
        busy =
            if (choice == null) when (kind) {
                "wifi" -> "Searching for Wi-Fi networks…"
                "bluetooth" -> "Searching for Bluetooth devices…"
                else -> "Finding audio outputs…"
            }
            else if (kind == "bluetooth") "Pairing… Check the desktop for prompts."
            else "Connecting…"
        error = ""
        scope.launch {
            try {
                val fields =
                    mutableListOf(
                        "kind" to kind,
                        "action" to if (choice == null) "scan" else "select",
                    )
                if (choice != null) fields += "id" to choice.getString("id")
                if (password != "") fields += "password" to password
                items = b.send("/devices", fields).rows("items")
                network = null
                password = ""
            } catch (e: Exception) {
                error = e.message.orEmpty()
            } finally {
                busy = ""
            }
        }
    }
    LaunchedEffect(kind) { request() }
    ShowLoading(busy)
    Sheet(
        when (kind) {
            "wifi" -> "Wi-Fi networks"
            "bluetooth" -> "Bluetooth devices"
            else -> "Audio output"
        },
        close,
    ) {
        if (error != "") Txt(error, 14, C.danger, lines = 4)
        if (network != null) {
            Field(network!!.s("label"), password, true) { password = it }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Key("Connect", enabled = busy.isEmpty() && password != "") { request(network) }
                Key("Back", enabled = busy.isEmpty()) {
                    network = null
                    password = ""
                    error = ""
                }
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Key("Scan again", "scan", enabled = busy.isEmpty()) { request() }
                if (item.optBoolean("settingsAvailable"))
                    Key("Desktop settings", "sliders", enabled = busy.isEmpty(), click = settings)
            }
            if (items.isEmpty()) {
                if (busy.isNotEmpty()) Spacer(M.height(90.dp))
                else if (error.isEmpty()) Txt("No devices or networks found.")
            }
            items.forEach { device ->
                val selected = device.optBoolean("selected")
                val enabled = !selected && device.optBoolean("selectable", true)
                Row(
                    M.fillMaxWidth()
                        .frame(C.raised, C.line)
                        .clickable(enabled = enabled && busy.isEmpty()) {
                            if (device.optBoolean("passwordRequired")) {
                                network = device
                            } else request(device)
                        }
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(M.weight(1f)) {
                        Txt(device.s("label"), 16, if (enabled || selected) C.text else C.muted)
                        Txt(device.s("detail"), 12, C.muted)
                    }
                    if (selected) Icon("check", 20, C.green)
                }
            }
        }
    }
}

internal val monitorModes = listOf("standard", "fps1", "fps2", "racing", "rts", "game1", "game2", "custom")
internal val monitorNames =
    listOf("Standard", "FPS1", "FPS2", "Racing", "RTS", "Game 1", "Game 2", "Custom FPS2")
internal val monitorSymbols =
    listOf(
        "display-spark",
        "crosshair",
        "target-lock",
        "checkered-flag",
        "chess-rook",
        "arcade-ship",
        "gamepad",
        "calibration",
    )

@Composable
fun Monitor() {
    val vm = VM.current
    val b = Link.current
    var preview by remember { mutableStateOf<Float?>(null) }
    val reading = feed("/monitor", 3500, !vm.busy && preview == null)
    val d = reading.data
    val max = d.optInt("maximum", 100).coerceAtLeast(1)
    val v = d.optInt("brightness") / max.toFloat()
    fun command(action: String, value: String) =
        vm.send(b, "/monitor", listOf("action" to action, "value" to value))
    ShowLoading(
        when {
            vm.busy -> "Applying monitor settings…"
            d.length() == 0 && reading.error.isEmpty() -> "Reading monitor…"
            else -> ""
        }
    )
    val status =
        reading.error.ifBlank {
            vm.feedback.ifBlank {
                when {
                    d.s("mode") == "unknown" -> "Unknown game mode"
                    else -> ""
                }
            }
        }
    Column(
        M.widthIn(max = 900.dp).fillMaxSize().padding(20.dp, 36.dp),
        Arrangement.spacedBy(8.dp),
    ) {
        if (status != "") Txt(status, 13, C.danger, m = M.align(Alignment.End), lines = 2)
        CompositionLocalProvider(Theme provides hardware) {
            repeat(2) { row ->
                Row(M.weight(1f), Arrangement.spacedBy(8.dp)) {
                    repeat(4) { col ->
                        val i = row * 4 + col
                        val chosen = d.s("mode") == monitorModes[i]
                        val ink = if (d.length() == 0) C.edge else if (C.modern) C.tileInk(chosen) else if (chosen) C.red else C.muted
                        Box(
                            M.weight(1f).fillMaxHeight().frame(
                                if (C.styled) C.tile(i, chosen) else Color.Black,
                                C.line, folded = true, index = i,
                            ).clickable(
                                enabled = d.length() > 0 && !vm.busy
                            ) {
                                if (!chosen || i == 0) command("mode", monitorModes[i])
                            },
                            Alignment.Center,
                        ) {
                            Texture()
                            if (C.modern) TileContent(i, monitorNames[i], monitorSymbols[i], ink, ink, 36, 14, chosen)
                            else Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(monitorSymbols[i], 36, ink)
                                Txt(monitorNames[i], if (C.cut) 17 else 14, ink)
                                if (chosen)
                                    Row(horizontalArrangement = Arrangement.spacedBy(1.dp)) {
                                        repeat(6) { Spacer(M.size(4.dp, 3.dp).background(ink)) }
                                    }
                            }
                        }
                    }
                }
            }
            Box(M.fillMaxWidth().frame(if (C.styled) C.panel else Color.Black, C.line)) {
                Box(M.matchParentSize()) { Texture() }
                Row(
                    M.fillMaxWidth().padding(12.dp, 8.dp),
                    Arrangement.spacedBy(12.dp),
                    Alignment.CenterVertically,
                ) {
                    Icon("sun", 18, C.red)
                    val enabled = d.optBoolean("brightnessEnabled")
                    Column {
                        Txt("BRIGHTNESS", 11, C.muted, pixel)
                        if (!enabled && d.length() > 0)
                            Txt(
                                if (d.s("mode") in listOf("standard", "custom")) "Unavailable"
                                else "Locked",
                                11,
                                C.muted,
                            )
                    }
                    Slider(
                        "Monitor brightness",
                        v,
                        enabled && !vm.busy,
                        M.weight(1f),
                        { preview = it },
                        trackColor = C.red,
                    ) {
                        command("brightness", (it * max).roundToInt().toString())
                    }
                    Txt(
                        if (d.isNull("brightness")) "—" else "${((preview?:v)*100).roundToInt()}%",
                        16,
                        C.text,
                        mono,
                    )
                    if (!d.isNull("contrast") || !d.isNull("gamma")) Txt(
                        "CONTRAST " +
                            d.s("contrast").ifBlank { "—" } +
                            "   GAMMA " +
                            d.s("gamma").ifBlank { "—" },
                        11,
                        C.muted,
                        mono,
                    )
                }
            }
        }
    }
}
