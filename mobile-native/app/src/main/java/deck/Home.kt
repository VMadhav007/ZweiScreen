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
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.pager.*
import androidx.compose.foundation.text.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.input.pointer.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.res.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.unit.*
import kotlin.math.*
import kotlinx.coroutines.*

private val dockTravel = 60.dp

internal fun gridScale(height: Float, reserved: Float) =
    if (height > 0f) (1f - reserved / height).coerceIn(0f, 1f) else 1f

val nativePages = listOf("Dock", "Music", "Clock", "Media", "Monitor", "Metrics")
val icons = listOf("grid", "music", "clock", "play", "monitor", "activity")

@Composable
fun Home(active: Boolean) {
    val vm = VM.current
    val bridge = Link.current
    LaunchedEffect(active, bridge) {
        if (active) vm.watchRefresh(bridge)
    }
    val saved = Pref.current["deckLayout"]
    val layout = remember(saved) { saved?.let { runCatching { parseLayout(org.json.JSONObject(it)) }.getOrNull() } }
    val pages = layout ?: nativePages.mapIndexed { i, name -> DeckPage(i, name, emptyList()) }
    key(pages) {
        val editor = remember { mutableStateOf<CropRequest?>(null) }
        val crop = editor.value
        CompositionLocalProvider(LocalCropEditor provides editor, LocalSymbols provides rememberSymbols()) {
            Box(M.fillMaxSize()) {
                // Preserve the current page and dock position without exposing controls behind the crop.
                Box(if (crop == null) M else M.clearAndSetSemantics {}.drawWithContent {}) {
                    DeckPager(active && crop == null, pages)
                }
                if (crop != null) CropEditor(crop) { editor.value = null }
            }
        }
    }
}

@Composable
private fun DeckPager(active: Boolean, pages: List<DeckPage>) {
    val loading = remember { mutableStateOf("") }
    val pager = rememberPagerState { pages.size }
    var shortcut by rememberSaveable { mutableStateOf("") }
    var origin by rememberSaveable { mutableIntStateOf(-1) }
    var destination by rememberSaveable { mutableIntStateOf(-1) }
    // A hidden native page can still be opened inside the originating grid slot.
    fun kindAt(position: Int) = if (position == destination) shortcutKind(shortcut) else pages[position].kind
    val scope = rememberCoroutineScope()
    val vm = VM.current
    val motion = Motion.current
    var menu by remember { mutableStateOf(false) }
    var sheet by remember { mutableStateOf("") }
    var widgetSelection by remember { mutableStateOf("media") }
    var shown by rememberSaveable { mutableStateOf(true) }
    var full by rememberSaveable { mutableIntStateOf(-1) }
    fun isFace(position: Int) = kindAt(position) == 2 &&
        (position != destination || clockTab(shortcut) == 0)
    // Only a tap, bottom swipe or Back should reveal navigation on a clock face.
    var clockDock by remember(pager.settledPage) { mutableStateOf(false) }
    val haptics = LocalHapticFeedback.current
    fun clockSettings() {
        clockDock = false
        full = 2
        sheet = "clock"
        haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
    }
    val visible = shown && full < 0 && (!isFace(pager.settledPage) || clockDock)
    fun reveal() {
        clockDock = isFace(pager.currentPage)
        full = -1
        shown = true
    }
    fun expand(on: Boolean) {
        if (on) {
            clockDock = false
            full = kindAt(pager.currentPage)
        } else reveal()
    }
    val progress =
        animateFloatAsState(
            if (visible) 1f else 0f,
            tween(
                if (!motion) 0 else if (visible) 230 else 175,
                easing = if (visible) EaseOutCubic else EaseInCubic,
            ),
            label = "Dock",
        )
    LaunchedEffect(pager.settledPage) {
        vm.feedback = ""
        if (pager.settledPage != destination)
            destination = -1
        val kind = kindAt(pager.settledPage)
        if (isFace(pager.settledPage)) full = 2
        else if (full != kind) full = -1
    }
    BackHandler(destination >= 0) {
        destination = -1
        reveal()
        if (origin in pages.indices) scope.launch { pager.scrollToPage(origin) }
    }
    BackHandler(menu || full >= 0 || !shown) { if (menu) menu = false else {
            if (shortcut == "Lyrics") destination = -1
            reveal()
        } }
    // React Native SafeAreaView retains the landscape navigation inset in immersive mode.
    val safeSides = WindowInsets.displayCutout.union(WindowInsets.navigationBarsIgnoringVisibility)
        .only(WindowInsetsSides.Horizontal)
    val dockData = feed("/connection?radios=1", 2500,
        active && kindAt(pager.settledPage) == 0 && !pager.isScrollInProgress && sheet == "")
    Box(M.fillMaxSize().background(C.bg), Alignment.Center) {
        Wallpaper(active && sheet == "" && full != 1 && full != 3, full == 1 || full == 3)
        HorizontalPager(pager, M.fillMaxSize(), userScrollEnabled = sheet.isEmpty() && full != 3 && full != 1) { position ->
            val page = pages[position]
            val index = kindAt(position)
            val face = isFace(position)
            val expanded = full == index
            val on =
                active && pager.settledPage == position && sheet == "" &&
                    (index == 6 || !pager.isScrollInProgress)
            CompositionLocalProvider(Active provides on, PanelLoading provides loading) {
                Box(
                    M.fillMaxSize()
                        .then(
                            if (face) M.windowInsetsPadding(WindowInsets.displayCutout).padding(8.dp)
                            else if (index == 6) M.windowInsetsPadding(WindowInsets.displayCutout)
                            else if (index == 3 || full == 1) M
                            else
                                M.windowInsetsPadding(
                                    safeSides
                                )
                        )
                        .graphicsLayer {
                            // The clock fills the viewport even while the next page is still settling.
                            if (face && (!clockDock || position != pager.settledPage)) return@graphicsLayer
                            val t = progress.value
                            if (index == 6) {
                                // Keep the full grid measured once, centered above the moving dock.
                                val reserved = dockTravel.toPx() * t
                                val scale = gridScale(size.height, reserved)
                                scaleX = scale
                                scaleY = scale
                                translationY = -reserved / 2f
                            } else {
                                translationY = -14.dp.toPx() * t
                                scaleX = 1 - t * (if (index in 1..3) .06f else .02f)
                                scaleY = 1 - t * .06f
                            }
                            if (motion)
                                alpha =
                                    1 -
                                        .14f *
                                            abs(pager.getOffsetDistanceInPages(position))
                                                .coerceAtMost(1f)
                        },
                    Alignment.Center,
                ) {
                    fun open(action: String) {
                        if (action == "Lyrics") {
                            origin = position
                            shortcut = action
                            destination = position
                            full = 1
                        } else if (action == "Media library") sheet = "media"
                        else {
                            origin = position
                            shortcut = action
                            val target = if (clockTab(action) > 0) -1
                                else pages.indexOfFirst { it.kind == shortcutKind(action) }
                            if (target < 0 && shortcutKind(action) == 2 && clockTab(action) == 0) full = 2
                            destination = if (target < 0) position else target
                            scope.launch {
                                if (target >= 0) pager.scrollToPage(target)
                                if (action == "Time") clockSettings()
                            }
                        }
                    }
                    when (index) {
                        0 -> Dock(page.dock, dockData, ::open)
                        1 -> Music(expanded, ::expand)
                        2 -> {
                            val action = if (position == destination) shortcut else ""
                            key(action) {
                                CompositionLocalProvider(OriginalClockFonts provides true) {
                                    val tool = clockTab(action)
                                    if (tool == 0) Faces(true, toggleDock = { expand(visible) },
                                        settings = ::clockSettings)
                                    else ClockTool(expanded, visible, ::expand, tool)
                                }
                            }
                        }
                        3 -> Media(expanded, ::expand)
                        4 -> Monitor()
                        5 -> Metrics()
                        else -> WidgetGrid(page.tiles, ::open) { widget ->
                            widgetSelection = "widgetMedia.${widget.widgetId}"
                            sheet = "media"
                        }
                    }
                }
            }
        }
        // Outside the translated pager, so the indicator stays at the screen center.
        if (loading.value.isNotEmpty()) LoadingOverlay(loading.value)
        if (vm.transfer.isNotEmpty()) LoadingOverlay(vm.transfer)
        if (menu)
            Spacer(
                M.matchParentSize().clickable(interactionSource = null, indication = null) {
                    menu = false
                }
            )
        val swipe =
            M.pointerInput(visible) {
                awaitEachGesture {
                    val start = awaitFirstDown(false).position
                    while (true) {
                        val e = awaitPointerEvent(PointerEventPass.Initial)
                        if (e.changes.size != 1) break
                        val p = e.changes.first()
                        val delta = p.position - start
                        val travel = delta.y * (if (visible) 1 else -1)
                        if (travel > 18.dp.toPx() && travel > abs(delta.x) * 1.25f) {
                            p.consume()
                            menu = false
                            if (visible) shown = false else reveal()
                            break
                        }
                        if (!p.pressed) break
                    }
                }
            }
        BoxWithConstraints(
            M.align(Alignment.BottomCenter)
                .then(if (pages[pager.currentPage].kind == 3) M else M.windowInsetsPadding(safeSides))
                .padding(8.dp)
                .widthIn(max = 528.dp)
                .fillMaxWidth()
                .graphicsLayer {
                    // Move the dock away with the swipe instead of shrinking the incoming face.
                    val incoming = pages.indices.firstOrNull {
                        it != pager.settledPage && isFace(it) && abs(pager.getOffsetDistanceInPages(it)) < 1f
                    }
                    val amount = when {
                        !clockDock && isFace(pager.settledPage) -> 0f
                        incoming != null -> minOf(progress.value, abs(pager.getOffsetDistanceInPages(incoming)))
                        else -> progress.value
                    }
                    translationY = (1 - amount) * (size.height + 12.dp.toPx())
                }
                .then(if (visible) swipe else M)
                .then(if (C.style == AppTheme.Aura || C.style == AppTheme.Glow) {
                    val shell = androidx.compose.foundation.shape.RoundedCornerShape(25.dp)
                    M.clip(shell).background(C.nav).border(1.dp, Color.White.copy(.18f), shell)
                } else M.frame(C.nav, C.edge))
                .padding(3.dp)
        ) {
            val tab = (maxWidth - 46.dp) / pages.size
            val compact = tab < 60.dp || LocalDensity.current.fontScale > 1.2f
            if (C.styled) {
                val radius = if (C.style == AppTheme.Block) 0.dp else if (C.modern) 22.dp else 8.dp
                Spacer(M.offset {
                    IntOffset(((pager.currentPage + pager.currentPageOffsetFraction) * tab.toPx()).roundToInt(), 0)
                }.width(tab).height(44.dp).background(C.pop, androidx.compose.foundation.shape.RoundedCornerShape(radius)))
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                pages.forEachIndexed { i, page ->
                    val name = page.name
                    val tabInk = if (C.modern) lerp(Color.Black, C.navInk,
                        abs(pager.getOffsetDistanceInPages(i)).coerceIn(0f, 1f)) else C.navInk
                    Column(
                        M.width(tab)
                            .height(44.dp)
                            .clickable {
                                menu = false
                                destination = -1
                                scope.launch {
                                    if (motion) pager.animateScrollToPage(i)
                                    else pager.scrollToPage(i)
                                }
                            }
                            .semantics {
                                contentDescription = name
                                selected = pager.currentPage == i
                            }
                            .padding(bottom = 5.dp),
                        Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
                        Alignment.CenterHorizontally,
                    ) {
                        Icon(page.navIcon.ifBlank { icons.getOrElse(page.kind) { "grid" } }, 20, tabInk)
                        val font = if (C.cut) 13 else 10
                        val labelSize = if (compact) minOf(font.toFloat(),
                            tab.value / (.58f * name.length.coerceAtLeast(1))).coerceAtLeast(8f) else font.toFloat()
                        BasicText(name, style = androidx.compose.ui.text.TextStyle(
                            color = if (C.styled) tabInk else C.muted,
                            fontFamily = if (C.cut) deckCut else body,
                            fontSize = with(LocalDensity.current) { labelSize.dp.toSp() }),
                            maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                    }
                }
                Spacer(M.width(2.dp))
                Spacer(M.width(1.dp).height(44.dp).background(C.line))
                Box(
                    M.size(43.dp, 44.dp)
                        .clickable { menu = !menu }
                        .semantics { contentDescription = "More settings" },
                    Alignment.Center,
                ) {
                    Icon("more", 22, if (C.modern) C.navInk else if (menu) C.red else C.text)
                }
            }
            Row(
                M.align(Alignment.BottomStart).offset {
                    IntOffset(
                        ((pager.currentPage + pager.currentPageOffsetFraction + .5f) * tab.toPx() -
                                14.5.dp.toPx())
                            .roundToInt(),
                        -2.dp.roundToPx(),
                    )
                },
                Arrangement.spacedBy(1.dp),
            ) {
                if (!C.modern) repeat(6) { Spacer(M.size(4.dp, 3.dp).background(C.red)) }
            }
        }
        if (!visible && full != 1)
            Box(
                M.align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(if (kindAt(pager.currentPage) == 2 && !isFace(pager.currentPage)) 18.dp else 36.dp)
                    .then(swipe),
                Alignment.BottomCenter,
            ) {
                Box(
                    M.width(96.dp)
                        .fillMaxHeight()
                        .clickable(interactionSource = null, indication = null) { reveal() }
                        .padding(bottom = 8.dp),
                    Alignment.BottomCenter,
                ) {
                    if (full < 0) Spacer(M.size(36.dp, 4.dp).background(C.edge))
                }
            }
        Box(
            M.align(Alignment.BottomCenter)
                .widthIn(max = 528.dp)
                .fillMaxWidth()
                .padding(bottom = 64.dp),
            Alignment.BottomEnd,
        ) {
            androidx.compose.animation.AnimatedVisibility(
                menu,
                enter = fadeIn(tween(150)) + slideInVertically(tween(150)) { it / 12 },
                exit = fadeOut(tween(80)),
            ) {
                Column(M.frame(C.panel, C.edge).padding(4.dp)) {
                    listOf("Themes" to "palette", "City" to "map-pin", "Background settings" to "sliders")
                        .forEach { (name, icon) ->
                            Row(
                                M.width(226.dp)
                                    .height(44.dp)
                                    .clickable {
                                        menu = false
                                        sheet = when (name) { "Themes" -> "themes"; "City" -> "city"; else -> "background" }
                                    }
                                    .padding(horizontal = 12.dp),
                                Arrangement.spacedBy(10.dp),
                                Alignment.CenterVertically,
                            ) {
                                Icon(icon)
                                Txt(name, 16)
                            }
                        }
                }
            }
        }
        when (sheet) {
            "clock" -> CompositionLocalProvider(OriginalClockFonts provides true) {
                ClockSettings { sheet = "" }
            }
            "city" -> CitySettings { sheet = "" }
            "themes" -> Themes { sheet = "" }
            "media" -> Library("media", widgetSelection) {
                widgetSelection = "media"
                sheet = ""
            }
            "background" -> Library("background") { sheet = "" }
        }
        Alerts(active)
    }
}
