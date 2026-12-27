@file:OptIn(
    androidx.compose.foundation.ExperimentalFoundationApi::class,
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class,
)

package deck

import android.app.Application
import android.content.pm.ActivityInfo
import android.hardware.display.DisplayManager
import android.os.Build
import android.view.OrientationEventListener
import android.view.View
import android.content.Context
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.*
import androidx.activity.viewModels
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.pager.*
import androidx.compose.foundation.text.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.input.pointer.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.res.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.*
import androidx.compose.ui.unit.*
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import androidx.lifecycle.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlin.math.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import org.json.JSONObject

val Context.store by preferencesDataStore("deck")

internal fun clockPreferences(clock: JSONObject): Map<String, String> {
    val color = clock.getString("color")
    require(hexInk(color) != null)
    if (clock.length() == 1) return mapOf("ink" to color)
    val face = faces.indexOf(clock.getString("face"))
    val brightness = clock.getInt("brightness")
    require(face >= 0 && brightness in 0..100)
    return mapOf("face" to (face + 1).toString(), "ink" to color,
        "brightness" to (brightness / 100f).toString(),
        "seconds" to clock.getBoolean("seconds").toString(),
        "military" to clock.getBoolean("military").toString())
}

internal const val NOTICE_DURATION_MS = 5_000L

private class TimedNotice(private val scope: CoroutineScope) {
    private var expiry: Job? = null
    var text by mutableStateOf("")
        private set

    fun show(message: String) {
        expiry?.cancel()
        text = message
        expiry = if (message.isBlank()) null else scope.launch {
            delay(NOTICE_DURATION_MS)
            text = ""
        }
    }
}

class Deck(app: Application) : AndroidViewModel(app) {
    private val store = app.store
    val watch = Watch()
    val positions = mutableMapOf<String, Long>()
    internal var forecast: Forecast? = null
    internal val covers = CoverCache()
    internal var shortcutAppearance by mutableStateOf(emptyMap<String, String>())
        private set

    fun rememberShortcuts(connection: JSONObject) {
        if (!connection.has("shortcuts")) return
        shortcutAppearance = connection.rows("shortcuts").associate { shortcut ->
            shortcut.s("label") to shortcut.s("icon").ifBlank {
                if (shortcut.optBoolean("website")) "globe" else ""
            }
        }
    }

    val settings =
        store.data
            .map { p -> p.asMap().mapKeys { it.key.name }.mapValues { it.value.toString() } }
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    fun save(vararg entries: Pair<String, Any>) {
        viewModelScope.launch {
            store.edit { p ->
                entries.forEach { (k, v) -> p[stringPreferencesKey(k)] = v.toString() }
            }
        }
    }

    private val wallpaperRetry = MutableStateFlow(0)
    private var wallpaperPending = false

    init {
        viewModelScope.launch {
            val link = Bridge()
            // Observe preference changes, not recompositions or playback updates.
            val ids = store.data.map { it[stringPreferencesKey("background")].orEmpty() }
                .distinctUntilChanged()
            combine(ids, wallpaperRetry) { id, _ -> id }.conflate().collect { id ->
                try {
                    app.publishWallpaper(link, id)
                    wallpaperPending = false
                } catch (_: Exception) {
                    ensureActive()
                    // No retry loop while disconnected. A manual Refresh retries it.
                    wallpaperPending = true
                }
            }
        }
        // Remove credentials left by upgrades from the wireless client.
        viewModelScope.launch {
            store.edit { prefs ->
                for (name in listOf("host", "key", "usbOnly", "savedWifiHost", "savedWifiKey"))
                    prefs.remove(stringPreferencesKey(name))
            }
        }
    }

    var refreshing by mutableStateOf(false)
        private set

    var transfer by mutableStateOf("")
        private set

    private var colorSync: Job? = null

    fun setClockColor(bridge: Bridge, color: String) {
        save("ink" to color)
        colorSync?.cancel()
        colorSync = viewModelScope.launch {
            delay(180)
            try {
                bridge.send("/clock-color", listOf("color" to color))
            } catch (e: Exception) {
                ensureActive()
                feedback = "Clock color saved on phone only. Check the PC bridge."
            }
        }
    }

    private val stockLayout by lazy {
        val pages = org.json.JSONArray()
        nativePages.forEach { name ->
            pages.put(JSONObject().put("type", name).put("name", name)
                .put("visible", true).put("tiles", org.json.JSONArray()))
        }
        JSONObject().put("version", 1).put("pages", pages).toString()
    }

    private var snapshotPrefs: Preferences? = null
    private var snapshotLayout = ""
    private suspend fun currentLayout(): String {
        val prefs = store.data.first()
        if (prefs == snapshotPrefs) return snapshotLayout
        val raw = prefs[stringPreferencesKey("deckLayout")] ?: stockLayout
        val layout = JSONObject(raw)
        var changed = false
        layout.rows("pages").forEachIndexed { pageIndex, page ->
            page.rows("tiles").forEachIndexed { tileIndex, tile ->
                val action = tile.s("action")
                val music = action == "Open Music" || action == "Now playing"
                if (music || action == "Time" || action == "Date") {
                    val id = tile.optString("widgetId", "legacy_${pageIndex}_$tileIndex")
                    val field = if (music) "musicFace" else "calendarFace"
                    val choices = if (music) musicFaces else calendarFaces
                    val initial = tile.optString(field, choices.first())
                    val face = prefs[stringPreferencesKey("widgetFace.$id.$action")]?.removePrefix("$initial:")
                    if (face != null && face != initial && face in choices) {
                        tile.put(field, face)
                        changed = true
                    }
                }
            }
        }
        val brightness = prefs[stringPreferencesKey("wallpaperBrightness")]?.toIntOrNull()
        if (brightness != null && brightness in 0..100 && brightness != layout.optInt("wallpaperBrightness", 42)) {
            layout.put("wallpaperBrightness", brightness)
            changed = true
        }
        val ink = prefs[stringPreferencesKey("ink")]
        if (hexInk(ink) != null && ink != layout.optJSONObject("clock")?.s("color")) {
            layout.put("clock", (layout.optJSONObject("clock") ?: JSONObject()).put("color", ink))
            changed = true
        }
        val clock = layout.optJSONObject("clock")
        if (clock != null && clock.has("face")) {
            val face = prefs[stringPreferencesKey("face")]?.toIntOrNull()?.let { faces.getOrNull(it - 1) }
            val level = prefs[stringPreferencesKey("brightness")]?.toFloatOrNull()?.let { (it * 100).roundToInt() }
            val values = mapOf("face" to face, "brightness" to level,
                "seconds" to prefs[stringPreferencesKey("seconds")]?.toBooleanStrictOrNull(),
                "military" to prefs[stringPreferencesKey("military")]?.toBooleanStrictOrNull())
            for ((key, value) in values) if (value != null && clock.opt(key) != value) {
                clock.put(key, value)
                changed = true
            }
        }
        snapshotLayout = if (changed) layout.toString() else raw
        snapshotPrefs = prefs
        return snapshotLayout
    }

    private var hashedLayout = ""
    private var layoutDigest = ""
    private fun digest(raw: String): String {
        if (raw != hashedLayout) {
            layoutDigest = java.security.MessageDigest.getInstance("SHA-256").digest(raw.toByteArray())
                .joinToString("") { "%02x".format(it) }
            hashedLayout = raw
        }
        return layoutDigest
    }

    suspend fun watchRefresh(bridge: Bridge) {
        val key = stringPreferencesKey("pcRefresh")
        var previous = store.data.first()[key].orEmpty()
        while (currentCoroutineContext().isActive) {
            try {
                val raw = currentLayout()
                val digest = digest(raw)
                val response = bridge.get("/refresh?since=$previous", layoutDigest = digest)
                if (response.optBoolean("syncLayout")) {
                    if (!refreshing && currentLayout() == raw)
                        bridge.send("/phone-layout", listOf("layout" to raw))
                    else delay(250)
                    continue
                }
                val id = response.getString("id")
                if (id.isEmpty()) continue
                while (refreshing) delay(250)
                refreshLayout(bridge, id)
                previous = id
            } catch (e: java.io.IOException) {
                delay(if (e is BridgeError && e.status == 404) 60000 else 5000)
            } catch (e: org.json.JSONException) {
                delay(5000)
            }
        }
    }

    fun refreshLayout(bridge: Bridge, requestId: String? = null) {
        if (refreshing) return
        refreshing = true
        viewModelScope.launch {
            val message = try {
                colorSync?.join()
                val current = currentLayout()
                val fingerprint = digest(current)
                val data = try {
                    bridge.get("/layout", layoutDigest = fingerprint)
                } catch (e: BridgeError) {
                    if (e.status != 409) throw e
                    bridge.send("/phone-layout", listOf("layout" to current))
                    bridge.get("/layout", layoutDigest = fingerprint)
                }
                if (wallpaperPending) wallpaperRetry.value++
                val pages = parseLayout(data)
                val art = data.remove("art") as? JSONObject
                val raw = data.toString()
                val unchanged = settings.value["deckLayout"] == raw
                val clock = data.optJSONObject("clock")?.let(::clockPreferences)
                store.edit { prefs ->
                    prefs[stringPreferencesKey("deckLayout")] = raw
                    val level = data.optInt("wallpaperBrightness", 42).coerceIn(0, 100).toString()
                    val synced = stringPreferencesKey("pcWallpaperBrightness")
                    if (prefs[synced] != level) prefs[stringPreferencesKey("wallpaperBrightness")] = level
                    prefs[synced] = level
                    if (requestId != null) prefs[stringPreferencesKey("pcRefresh")] = requestId
                    clock?.forEach { (key, value) -> prefs[stringPreferencesKey(key)] = value }
                }
                val result = art?.let {
                    getApplication<Application>().pullArt(bridge, it) { name -> transfer = name }
                }
                if (result != null) result
                else if (art == null) "Layout refreshed. Update the PC bridge for media."
                else if (unchanged) "Layout and media up to date"
                else "Layout refreshed · ${pages.size} visible pages"
            } catch (e: BridgeError) {
                when (e.status) {
                    404 -> "Update and restart the PC bridge, then tap Refresh"
                    503 -> "Cannot read layout. Save it again in the PC editor."
                    else -> "Bridge error ${e.status}. Previous layout kept."
                }
            } catch (e: Exception) {
                ensureActive()
                if (e is java.io.IOException) "Refresh failed. Check USB or Wi-Fi and the PC bridge."
                else "Invalid layout. Previous layout kept."
            } finally {
                transfer = ""
                refreshing = false
            }
            refreshNotice.show(message)
        }
    }

    var busy by mutableStateOf(false)
    private val refreshNotice = TimedNotice(viewModelScope)
    val refreshMessage get() = refreshNotice.text
    private val actionNotice = TimedNotice(viewModelScope)
    var feedback: String
        get() = actionNotice.text
        set(value) = actionNotice.show(value)
    var revision by mutableIntStateOf(0)

    fun send(
        b: Bridge,
        path: String,
        fields: List<Pair<String, String>>,
        done: (JSONObject) -> Unit = {},
    ) {
        if (busy) return
        busy = true
        feedback = ""
        viewModelScope.launch {
            try {
                val result = b.send(path, fields)
                feedback = result.s("message")
                done(result)
            } catch (e: Exception) {
                ensureActive()
                feedback = e.message.orEmpty()
            } finally {
                busy = false
                revision++
            }
        }
    }
}

internal fun landscapeSide(angle: Int): Int? = when (angle) {
    in 60..120 -> ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE
    in 240..300 -> ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
    else -> null
}

class MainActivity : ComponentActivity() {
    private val model by viewModels<Deck>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if (Build.VERSION.SDK_INT >= 28) window.attributes =
            window.attributes.apply {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        watchLegacyBars()
        enterImmersive()
        setContent {
            val prefs by model.settings.collectAsStateWithLifecycle()
            val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
            val state by lifecycle.currentStateFlow.collectAsState()
            val active = state.isAtLeast(Lifecycle.State.RESUMED)
            val bridge = remember { Bridge() }
            CompositionLocalProvider(
                VM provides model,
                Pref provides prefs,
                Link provides bridge,
                Theme provides AppTheme.from(prefs).palette,
                Active provides active,
                Motion provides (active && android.animation.ValueAnimator.areAnimatorsEnabled()),
            ) {
                Home(active)
            }
        }
    }

    // A 180° turn can change the display without recreating the activity or changing focus.
    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(id: Int) = Unit
        override fun onDisplayRemoved(id: Int) = Unit
        override fun onDisplayChanged(id: Int) {
            if (window.decorView.display?.displayId == id) {
                val rotation = window.decorView.display?.rotation
                if (rotation != lastRotation) {
                    lastRotation = rotation
                    restoreImmersive()
                    // The system can finish moving the navigation bar after focus is restored.
                    window.decorView.removeCallbacks(afterRotation)
                    window.decorView.postDelayed(afterRotation, 950)
                }
            }
        }
    }
    private var lastRotation: Int? = null

    // Some devices ignore sensorLandscape with system rotation locked. Keep the
    // last landscape side through upright and flat positions on handheld phones.
    private val orientation by lazy {
        object : OrientationEventListener(this) {
            override fun onOrientationChanged(angle: Int) {
                val side = landscapeSide(angle) ?: return
                if (requestedOrientation != side) {
                    enterImmersive()
                    requestedOrientation = side
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        getSystemService(DisplayManager::class.java).registerDisplayListener(displayListener, null)
        @Suppress("DEPRECATION")
        val rotation = windowManager.defaultDisplay.rotation
        val quarterTurn = rotation == android.view.Surface.ROTATION_90 ||
            rotation == android.view.Surface.ROTATION_270
        val landscape = resources.configuration.orientation ==
            android.content.res.Configuration.ORIENTATION_LANDSCAPE
        if (landscape == quarterTurn && orientation.canDetectOrientation())
            orientation.enable()
        restoreImmersive()
    }

    override fun onPause() {
        orientation.disable()
        getSystemService(DisplayManager::class.java).unregisterDisplayListener(displayListener)
        window.decorView.removeCallbacks(hideBars)
        window.decorView.removeCallbacks(afterRotation)
        super.onPause()
    }

    override fun onWindowFocusChanged(focus: Boolean) {
        super.onWindowFocusChanged(focus)
        if (focus) restoreImmersive()
    }

    @Suppress("DEPRECATION")
    private fun watchLegacyBars() {
        if (Build.VERSION.SDK_INT >= 30) return
        val mask = View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
        window.decorView.setOnSystemUiVisibilityChangeListener { flags ->
            // Sticky transient swipes retain the hide flags. Recover if Android clears them.
            if (flags and mask != mask && hasWindowFocus()) {
                window.decorView.removeCallbacks(hideBars)
                window.decorView.postOnAnimation(hideBars)
            }
        }
    }

    private val hideBars = Runnable {
        if (hasWindowFocus() && !isFinishing && !isDestroyed) enterImmersive()
    }

    private val afterRotation = Runnable { hideBars.run() }

    private fun restoreImmersive() {
        enterImmersive()
        // MIUI can reset visibility after the first window layout on rotation.
        window.decorView.removeCallbacks(hideBars)
        window.decorView.postDelayed(hideBars, 450)
    }

    @Suppress("DEPRECATION")
    private fun enterImmersive() {
        if (Build.VERSION.SDK_INT < 30) {
            window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
                View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION or
                View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
        } else {
            WindowCompat.getInsetsController(window, window.decorView).apply {
                systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                hide(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

}

val VM = staticCompositionLocalOf<Deck> { error("missing model") }
val Pref = compositionLocalOf<Map<String, String>> { emptyMap() }
val Link = compositionLocalOf { Bridge() }
val Motion = compositionLocalOf { true }
val Active = compositionLocalOf { false }
val M = Modifier
val pixel = FontFamily(Font(R.font.geistpixel))
val body = FontFamily(Font(R.font.geist))
val deckCut = FontFamily(Font(R.font.deck_cut))
val mono = FontFamily(Font(R.font.geistmono))

data class Palette(
    val bg: Color,
    val panel: Color,
    val raised: Color,
    val line: Color,
    val edge: Color,
    val text: Color,
    val muted: Color,
    val red: Color,
    val danger: Color,
    val green: Color,
    val cut: Boolean = false,
    val style: AppTheme = AppTheme.Dark,
)

val Dark =
    Palette(
        Color.Black,
        Color(0xff101010),
        Color(0xff1a1a1a),
        Color(0xff303030),
        Color(0xff6b6b6b),
        Color(0xfff4f4f0),
        Color(0xffa4a4a0),
        Color(0xfffa6b50),
        Color(0xffff6c71),
        Color(0xff90c9a5),
    )
val Light =
    Palette(
        Color(0xfff5f4ef),
        Color(0xffebeae4),
        Color(0xffe2e0d8),
        Color(0xffcccac1),
        Color(0xff77756e),
        Color(0xff171714),
        Color(0xff57564f),
        Color(0xffab371e),
        Color(0xffb5131a),
        Color(0xff2d6545),
    )
val Theme = compositionLocalOf { Dark }
internal val OriginalClockFonts = compositionLocalOf { false }
val C: Palette
    @Composable get() = Theme.current

@Composable
fun Modifier.frame(fill: Color, line: Color, clipContent: Boolean = false,
                   folded: Boolean = false, index: Int = 0): Modifier = when {
    C.modern -> themeFrame(C, fill, folded, index)
    C.cut -> cutCard(fill, C, folded)
    else -> pixelFrame(fill, line, clipContent)
}

private fun Modifier.pixelFrame(fill: Color, line: Color, clipContent: Boolean) = drawWithCache {
    val a = 3.dp.toPx()
    val w = size.width
    val h = size.height
    val path =
        Path().apply {
            moveTo(2 * a, 0f)
            lineTo(w - 2 * a, 0f)
            lineTo(w - 2 * a, a)
            lineTo(w - a, a)
            lineTo(w - a, 2 * a)
            lineTo(w, 2 * a)
            lineTo(w, h - 2 * a)
            lineTo(w - a, h - 2 * a)
            lineTo(w - a, h - a)
            lineTo(w - 2 * a, h - a)
            lineTo(w - 2 * a, h)
            lineTo(2 * a, h)
            lineTo(2 * a, h - a)
            lineTo(a, h - a)
            lineTo(a, h - 2 * a)
            lineTo(0f, h - 2 * a)
            lineTo(0f, 2 * a)
            lineTo(a, 2 * a)
            lineTo(a, a)
            lineTo(2 * a, a)
            close()
        }
    val stroke = Stroke(1.dp.toPx())
    onDrawWithContent {
        drawPath(path, fill)
        if (clipContent) clipPath(path) { this@onDrawWithContent.drawContent() }
        drawPath(path, line, style = stroke)
        if (!clipContent) drawContent()
    }
}

@Composable
fun Txt(
    s: String,
    size: Int = 14,
    color: Color = C.text,
    font: FontFamily = body,
    m: Modifier = M,
    lines: Int = 1,
    tracking: Float = 0f,
) {
    val display = C.cut && !OriginalClockFonts.current && lines == 1 && font != mono
    val typeface = if (display) deckCut else if (C.modern && font == pixel) body else font
    BasicText(
        s,
        m,
        style = TextStyle(color = color, fontSize = size.sp, fontFamily = typeface, letterSpacing = tracking.sp),
        maxLines = lines,
        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
    )
}

@Composable
fun Icon(name: String, size: Int = 22, color: Color = C.text, badge: Boolean = false) {
    val symbol = LocalSymbols.current[name]
    if (symbol != null) {
        SymbolIcon(symbol, size, color, name.startsWith("Website · "))
        return
    }
    if (LocalSymbols.current.isEmpty() && name.firstOrNull()?.isUpperCase() == true) {
        Spacer(M.size(size.dp))
        return
    }
    val theme = AppTheme.from(Pref.current)
    if (theme != AppTheme.Dark || name in listOf("map-pin", "palette", "lyrics")) {
        ThemeIcon(theme, name, size, color, badge)
        return
    }
    Spacer(
        M.size(size.dp).drawWithCache {
            val p = Path()
            val scale = this.size.width / 12
            (patterns[when (name) { "spotify" -> "music"; "tasks" -> "activity"; "screen-off" -> "monitor"; else -> name }] ?: patterns.getValue("grid")).forEachIndexed { i, v ->
                if (v == '#')
                    p.addRect(Rect(Offset(i % 12 * scale, i / 12 * scale), Size(scale, scale)))
            }
            onDrawBehind { drawPath(p, color) }
        }
    )
}

@Composable
fun Key(
    label: String,
    icon: String = "",
    selected: Boolean = false,
    enabled: Boolean = true,
    m: Modifier = M,
    only: Boolean = false,
    iconSize: Int = 22,
    click: () -> Unit,
) {
    val ink = if (selected && C.modern) Color.Black else if (selected) C.red else C.text
    Row(
        m.heightIn(min = 42.dp)
            .widthIn(min = 44.dp)
            .alpha(if (enabled) 1f else .43f)
            .then(if (C.style == AppTheme.Aura || C.style == AppTheme.Glow)
                M.clip(androidx.compose.foundation.shape.CircleShape).background(if (selected) C.pop else C.panel)
            else M.frame(if (C.styled && selected) C.pop else C.panel, if (selected) C.red else C.edge))
            .clickable(enabled = enabled, onClick = click)
            .semantics { contentDescription = label }
            .padding(8.dp, 5.dp),
        Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        Alignment.CenterVertically,
    ) {
        if (icon != "") Icon(icon, iconSize, ink)
        if (!only) Txt(label, 14, ink)
    }
}

@Composable
fun Field(
    label: String, value: String, secret: Boolean = false, placeholder: String = "",
    change: (String) -> Unit,
) {
    Txt(label, 12, C.muted, mono)
    BasicTextField(
        value,
        change,
        M.fillMaxWidth().then(if (placeholder.isEmpty()) M.frame(C.panel, C.edge)
            else M.background(C.raised, androidx.compose.foundation.shape.RoundedCornerShape(10.dp))
                .border(1.dp, C.text.copy(alpha = .65f), androidx.compose.foundation.shape.RoundedCornerShape(10.dp)))
            .padding(12.dp),
        decorationBox = { input ->
            Box {
                if (value.isEmpty() && placeholder.isNotEmpty()) Txt(placeholder, 15, C.muted, mono)
                input()
            }
        },
        singleLine = true,
        textStyle = TextStyle(color = C.text, fontFamily = mono, fontSize = 16.sp),
        cursorBrush = SolidColor(C.red),
        visualTransformation =
            if (secret) androidx.compose.ui.text.input.PasswordVisualTransformation()
            else androidx.compose.ui.text.input.VisualTransformation.None,
    )
}

@Composable
fun Sheet(title: String, close: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    BackHandler { close() }
    Box(M.fillMaxSize().background(Color.Black.copy(.78f)).imePadding(), Alignment.Center) {
        Spacer(M.matchParentSize().clickable { close() })
        Column(
            M.widthIn(max = 570.dp)
                .fillMaxWidth(.94f)
                .padding(vertical = 10.dp)
                .frame(C.panel, C.edge)
                .clickable(interactionSource = null, indication = null) {}
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
            Arrangement.spacedBy(9.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Txt(title, 21, C.text, pixel, M.weight(1f))
                Key("Close", "x", only = true, click = close)
            }
            content()
        }
    }
}

@Composable
fun Slider(
    label: String,
    value: Float,
    enabled: Boolean,
    m: Modifier = M,
    preview: (Float?) -> Unit = {},
    tape: Boolean = false,
    trackColor: Color? = null,
    commit: (Float) -> Unit,
) {
    var drag by remember { mutableStateOf<Float?>(null) }
    val current by rememberUpdatedState(commit)
    val color = if (enabled) C.red else C.edge
    val rest = C.edge
    val surface = hardware
    val v = (drag ?: value).coerceIn(0f, 1f)
    Canvas(
        m.height(36.dp)
            .semantics {
                contentDescription = label
                setProgress {
                    if (enabled) current(it)
                    enabled
                }
            }
            .pointerInput(enabled) {
                if (enabled)
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        down.consume()
                        fun update(x: Float) {
                            drag = (x / size.width).coerceIn(0f, 1f)
                            preview(drag)
                        }
                        update(down.position.x)
                        try {
                            while (true) {
                                val p = awaitPointerEvent().changes.first()
                                if (p.isConsumed) break
                                p.consume()
                                update(p.position.x)
                                if (!p.pressed) {
                                    current(drag!!)
                                    break
                                }
                            }
                        } finally {
                            drag = null
                            preview(null)
                        }
                    }
            }
    ) {
        val x = size.width * v
        if (trackColor != null) {
            val start = Offset(0f, center.y)
            val thumb = Offset(x, center.y)
            val tint = trackColor
            drawLine(surface.line, start, Offset(size.width, center.y), 2.dp.toPx())
            drawLine(if (enabled) tint else rest, start, thumb, 2.dp.toPx())
            drawCircle(if (enabled) tint else rest, 6.dp.toPx(), thumb)
            return@Canvas
        }
        if (tape) {
            val step = 4.64.dp.toPx()
            for (i in 0..(size.width / step).toInt()) {
                val px = step * i
                drawCircle(if (px < x) surface.red else rest, 1.3.dp.toPx(), Offset(px, center.y))
            }
            drawLine(surface.red, Offset(x, center.y - 14.dp.toPx()), Offset(x, center.y + 14.dp.toPx()), 2.dp.toPx())
            return@Canvas
        }
        for (i in 0..48) drawCircle(
            if (i / 48f <= v) color else rest,
            1.5.dp.toPx(),
            Offset(i * size.width / 48, center.y),
        )
        drawCircle(color, 6.dp.toPx(), Offset(x, center.y))
    }
}

data class Reading(
    val data: JSONObject = JSONObject(),
    val error: String = "",
    val at: Long = android.os.SystemClock.elapsedRealtime(),
)

@Composable
fun feed(path: String, ms: Long, enabled: Boolean = true): Reading {
    val vm = VM.current
    val b = Link.current
    val active = Active.current && enabled
    var reading by remember(path, b) { mutableStateOf(Reading()) }
    LaunchedEffect(active, path, b, vm.revision) {
        val decoder = FeedDecoder()
        var since = ""
        var legacy = false
        while (active && isActive) {
            try {
                val url =
                    if (path != "/media") path
                    else if (legacy) "/media"
                    else "/media/events?since=" + android.net.Uri.encode(since)
                val data = b.poll(url, decoder)
                if (path.startsWith("/connection") && data !== reading.data) vm.rememberShortcuts(data)
                // Identical metrics are still samples. Playing media needs a new time anchor.
                if (data !== reading.data || path == "/metrics" ||
                    (path == "/media" && data.s("status") == "Playing")) {
                    reading = Reading(data)
                }
                since = data.s("event")
                if (path != "/media" || legacy || since == "") delay(ms)
            } catch (e: Exception) {
                ensureActive()
                if (e is BridgeError && e.status == 404 && path == "/media" && !legacy) {
                    legacy = true
                    continue
                }
                val message = e.message.orEmpty()
                if (reading.error != message || reading.data.length() > 0)
                    reading = Reading(error = message)
                since = ""
                delay(3500)
            }
        }
    }
    return reading
}

val PanelLoading = staticCompositionLocalOf<MutableState<String>> { error("Missing loading overlay") }

@Composable
fun ShowLoading(message: String) {
    val loading = PanelLoading.current
    if (Active.current && message.isNotEmpty()) {
        DisposableEffect(loading, message) {
            loading.value = message
            onDispose { loading.value = "" }
        }
    }
}

@Composable
fun BoxScope.LoadingOverlay(message: String) {
    Box(
        M.matchParentSize().background(Color.Black.copy(alpha = .32f)).semantics {
            liveRegion = LiveRegionMode.Polite
            contentDescription = message
        },
        Alignment.Center,
    ) {
        Loader()
    }
}

@Composable
private fun Loader() {
    val ink = C.text
    val active = Motion.current
    val wave = remember { Animatable(0f) }
    LaunchedEffect(active) {
        if (active) wave.animateTo(1f, infiniteRepeatable(tween(2025, easing = LinearEasing)))
    }
    Canvas(M.size(32.dp)) {
        val step = size.width * .897f / 6
        val radius = size.width * .72f / 14
        for (y in 0..6) for (x in 0..6) {
            val ring = abs(x - 2) + abs(y - 2)
            val t = (wave.value - .12f * ring + 1) % 1
            val opacity =
                when {
                    !active -> .95f - .75f * ring / 8
                    t < .34f -> .075f + .925f * EaseInOut.transform(t / .34f)
                    t < .6f -> 1f - .73f * EaseInOut.transform((t - .34f) / .26f)
                    else -> .27f - .195f * EaseInOut.transform((t - .6f) / .4f)
                }
            drawCircle(
                ink.copy(opacity.coerceIn(0f, 1f)),
                radius,
                Offset(radius + x * step, radius + y * step),
            )
        }
    }
}
