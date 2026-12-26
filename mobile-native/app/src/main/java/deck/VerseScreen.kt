package deck

import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.foundation.gestures.drag
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.gestures.detectTapGestures
import kotlin.math.abs
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.*
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*

// Test the original touch, before touch slop or an inward system swipe moves it.
internal fun insideLyrics(x: Float, y: Float, width: Int, height: Int,
                          left: Float, top: Float, right: Float, bottom: Float) =
    x > left && x < width - right && y > top && y < height - bottom

internal fun lyricSwipe(dx: Float, dy: Float, threshold: Float): String = when {
    abs(dx) > maxOf(threshold, abs(dy)) -> if (dx < 0) "Next" else "Previous"
    abs(dy) > maxOf(threshold, abs(dx)) -> if (dy < 0) "StyleUp" else "StyleDown"
    else -> ""
}

internal enum class VerseMode { Constellation, Space, Pop, Orbit, Aura, Cover, Poster }

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun VerseScreen(reading: Reading, timeline: VerseTimeline, status: String,
                         accent: Color, secondary: Color, playback: (String) -> Unit) {
    val vm = VM.current
    val prefs = Pref.current
    var mode by rememberSaveable {
        mutableStateOf(VerseMode.entries.find { it.name == prefs["verse"] } ?: VerseMode.Constellation)
    }
    var hint by remember { mutableStateOf("") }
    fun change(delta: Int) {
        val modes = VerseMode.entries
        mode = modes[(mode.ordinal + delta + modes.size) % modes.size]
        hint = mode.name
        vm.save("verse" to hint)
    }
    LaunchedEffect(hint) { if (hint.isNotEmpty()) { delay(850); hint = "" } }
    val active = Active.current
    val motion = Motion.current
    val d = reading.data
    val playing = active && d.s("status") == "Playing"
    val ctx = LocalContext.current
    val renderer = remember(ctx, mode) { VersePainter(ctx.resources, mode) }
    val ms = remember { mutableLongStateOf(reading.position()) }
    // Only invalidate drawing. Neither the player nor the lyrics tree recomposes on a frame.
    LaunchedEffect(reading, playing, motion, mode, timeline, status) {
        val stack = mode == VerseMode.Aura
        while (isActive) {
            val now = reading.position()
            ms.longValue = now
            if (!playing || mode == VerseMode.Cover || status.isNotEmpty() ||
                now >= d.optLong("length") / 1000) break
            val i = timeline.index(now, stack)
            val next = if (stack) timeline.aura.getOrNull(i+1)?.at else timeline.beats.getOrNull(i+1)?.at
            val beat = if (stack) null else timeline.beats.getOrNull(i)
            val onset = if (stack) timeline.aura.getOrNull(i)?.at else beat?.at
            val deadline = minOf(next ?: Long.MAX_VALUE, beat?.lineEnd?.takeIf { it > now } ?: Long.MAX_VALUE)
            val rate = d.optDouble("rate", 1.0).coerceAtLeast(.1)
            val wait = if (deadline == Long.MAX_VALUE) Long.MAX_VALUE else ((deadline - now) / rate).toLong()
            val interval = when {
                !motion -> wait
                mode == VerseMode.Poster -> if (beat != null && now - beat.at < 200) 42L else wait
                mode == VerseMode.Pop -> {
                    if (beat != null && now - beat.at < 200) 16L
                    else if (beat != null && now < beat.lineEnd)
                        ((beat.lineEnd - now - 240) / rate).toLong().coerceAtLeast(16)
                    else wait
                }
                mode == VerseMode.Space -> 16L
                mode == VerseMode.Orbit -> 42L
                // Once lettering settles, redraw only when the glow changes.
                onset == null || now-onset > 200 -> 100L
                mode == VerseMode.Constellation -> 16L
                else -> 50L
            }
            if (interval == Long.MAX_VALUE) break
            delay(minOf(wait, interval).coerceAtLeast(12))
        }
    }
    val transport by rememberUpdatedState(playback)
    val toggle by rememberUpdatedState(if (playing) "Pause" else "Play")
    val density = LocalDensity.current
    val direction = androidx.compose.ui.platform.LocalLayoutDirection.current
    val edges = WindowInsets.systemGestures.union(WindowInsets.navigationBarsIgnoringVisibility)
        .union(WindowInsets.displayCutout)
    val side = with(density) { 48.dp.toPx() }
    val vertical = with(density) { 28.dp.toPx() }
    val left = maxOf(side, edges.getLeft(density, direction).toFloat())
    val right = maxOf(side, edges.getRight(density, direction).toFloat())
    val top = maxOf(vertical, edges.getTop(density).toFloat())
    val bottom = maxOf(vertical, edges.getBottom(density).toFloat())
    Box(M.fillMaxSize().background(Color.Black)
        .pointerInput(left, top, right, bottom) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val start = down.position
                if (!insideLyrics(start.x, start.y, size.width, size.height, left, top, right, bottom))
                    return@awaitEachGesture
                var delta = Offset.Zero
                val first = awaitTouchSlopOrCancellation(down.id) { change, over ->
                    delta = over
                    change.consume()
                } ?: return@awaitEachGesture
                val completed = drag(first.id) { change ->
                    delta += change.position - change.previousPosition
                    change.consume()
                }
                if (!completed) return@awaitEachGesture
                val threshold = 36.dp.toPx()
                when (val action = lyricSwipe(delta.x, delta.y, threshold)) {
                    "Next", "Previous" -> transport(action)
                    "StyleUp" -> change(1)
                    "StyleDown" -> change(-1)
                }
            }
        }.pointerInput(left, top, right, bottom) {
            detectTapGestures { tap ->
                if (!insideLyrics(tap.x, tap.y, size.width, size.height, left, top, right, bottom))
                    return@detectTapGestures
                if (abs(tap.x - size.width / 2f) <= size.width / 6f) transport(toggle)
                else if (mode == VerseMode.Cover &&
                    maxOf(abs(tap.x - size.width / 2f), abs(tap.y - size.height / 2f)) <=
                    minOf(size.height * .38f, size.width * .34f)) change(2)
            }
        }.semantics {
            contentDescription = mode.name
            onClick(toggle) { transport(toggle); true }
            customActions = listOf(
                CustomAccessibilityAction("Previous track") { transport("Previous"); true },
                CustomAccessibilityAction("Next track") { transport("Next"); true },
                CustomAccessibilityAction("Next style") { change(1); true },
                CustomAccessibilityAction("Previous style") { change(-1); true })
        }, Alignment.Center) {
        Canvas(M.fillMaxSize()) {
            renderer.draw(drawContext.canvas.nativeCanvas, size.width, size.height, timeline,
                ms.longValue, accent.toArgb(), secondary.toArgb(), motion)
        }
        if (mode == VerseMode.Cover) {
            BoxWithConstraints(M.fillMaxSize(), Alignment.Center) {
                val side = minOf(maxHeight * .76f, maxWidth * .68f)
                Box(M.size(side).clipToBounds(), Alignment.Center) {
                    // Kyomei's printed sleeve for local tracks without available art.
                    Canvas(M.fillMaxSize()) {
                        drawRect(Color(0xfff15b36))
                        val unit = size.width / 440
                        val black = Color(0xff191914)
                        val cream = Color(0xfff5e7cc)
                        rotate(-30.367f) {
                            repeat(54) { i ->
                                val t = i / 53f
                                drawCircle(if (i % 2 == 0) black else cream, (243-t*186)*unit,
                                    center + Offset(-70+t*147,23-t*61)*unit,
                                    style = Stroke((1.5f + 1.35f*kotlin.math.sin(t*Math.PI).toFloat())*unit))
                            }
                            val hole = center + Offset(77f,-38f)*unit
                            drawCircle(black,55*unit,hole)
                            drawCircle(cream,8*unit,hole)
                        }
                    }
                    Cover(d.s("art"), M.fillMaxSize())
                }
            }
        } else if (status.isNotEmpty()) Txt(status, 17, Color.White, body, M.padding(32.dp), 3)
        if (hint.isNotEmpty()) Txt(hint, 13, Color.White, mono,
            M.align(Alignment.TopCenter).padding(top = 12.dp).background(Color(0xbb000000)).padding(8.dp))
    }
}
