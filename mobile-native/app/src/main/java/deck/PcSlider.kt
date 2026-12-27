package deck

import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

internal fun sliderLevel(position: Float, length: Float, thickness: Float): Float =
    ((position - thickness) / (length - 1.45f * thickness).coerceAtLeast(1f)).coerceIn(0f, 1f)

@Composable
internal fun PcSlider(volume: Boolean, level: Float?, accent: Color, commit: (Float) -> Unit) {
    var drag by remember { mutableStateOf<Float?>(null) }
    var previous by remember { mutableFloatStateOf(.5f) }
    val send by rememberUpdatedState(commit)
    val current by rememberUpdatedState(level ?: 0f)
    val enabled = level != null
    val value = (drag ?: current).coerceIn(0f, 1f)
    val label = if (volume) "PC volume" else "PC brightness"
    val icon = if (!volume) "sun" else if (value == 0f) "volume-x" else "volume-2"
    BoxWithConstraints(M.fillMaxSize()
        .semantics {
            contentDescription = label
            stateDescription = if (enabled) "${(value * 100).roundToInt()}%" else "Unavailable"
            if (!enabled) disabled() else {
                progressBarRangeInfo = ProgressBarRangeInfo(value, 0f..1f)
                setProgress { send(it.coerceIn(0f, 1f)); true }
            }
        }.pointerInput(enabled) {
            if (enabled) awaitEachGesture {
                val down = awaitFirstDown(false, PointerEventPass.Initial)
                val vertical = size.height > size.width
                val length = maxOf(size.height, size.width).toFloat()
                val thickness = minOf(size.height, size.width).toFloat()
                fun axis(point: Offset) = if (vertical) length - point.y else point.x
                val button = axis(down.position) < thickness * .83f
                down.consume()
                if (!button) drag = sliderLevel(axis(down.position), length, thickness)
                try {
                    while (true) {
                        val p = awaitPointerEvent(PointerEventPass.Initial).changes.singleOrNull() ?: break
                        if (p.id != down.id || p.isConsumed) break
                        p.consume()
                        if (!button || (p.position - down.position).getDistance() > viewConfiguration.touchSlop)
                            drag = sliderLevel(axis(p.position), length, thickness)
                        if (!p.pressed) {
                            val low = if (volume) 0f else .05f
                            if (drag == null && current > low + .005f) previous = current
                            send(drag ?: if (current > low + .005f) low else previous)
                            break
                        }
                    }
                } finally { drag = null }
            }
        }) {
        val vertical = maxHeight > maxWidth
        val side = minOf(maxWidth, maxHeight)
        Canvas(M.fillMaxSize()) {
            val d = size.minDimension
            val length = size.maxDimension
            fun point(x: Float) = if (vertical) Offset(d / 2, length - x) else Offset(x, d / 2)
            val end = length - .45f * d
            val thumb = point(d + (end - d) * value)
            drawLine(Color.White.copy(.22f), point(d), point(end), d * .48f, StrokeCap.Round)
            if (enabled) {
                drawLine(accent.copy(.84f), point(d), thumb, d * .48f, StrokeCap.Round)
                drawCircle(Color.White, .105f * d, thumb)
            }
        }
        Box(M.align(if (vertical) Alignment.BottomCenter else Alignment.CenterStart)
            .padding(side * .14f).size(side * .72f).background(controlInk, CircleShape),
            Alignment.Center) {
            if (drag != null || !enabled) Txt(if (enabled) "${(value * 100).roundToInt()}" else "—",
                (side.value * .23f).toInt().coerceIn(9, 18), Color.White, mono)
            else Icon(icon, (side.value * .38f).toInt().coerceIn(12, 32), Color.White)
        }
    }
}

// The page already polls the player. Only this widget ticks between readings.
@Composable
internal fun PlaybackSlider(reading: Reading, accent: Color, busy: Boolean,
                            send: (String, String) -> Unit) {
    val data = reading.data
    val duration = data.optLong("length") / 1000
    val playing = data.s("status") == "Playing"
    val active = Active.current
    val canSeek = active && !busy && duration > 0 && data.optBoolean("seek")
    val position by produceState(reading.position(), reading, active) {
        value = reading.position()
        while (active && playing && value < duration) {
            kotlinx.coroutines.delay(1000 - value % 1000)
            value = reading.position()
        }
    }
    key(data.s("player"), data.s("track")) {
        var preview by remember { mutableStateOf<Float?>(null) }
        val commit by rememberUpdatedState(send)
        val fraction = preview ?: (position.toFloat() / duration.coerceAtLeast(1)).coerceIn(0f, 1f)
        val time = if (duration > 0) elapsed((fraction.toDouble() * duration).toLong()) else "--:--"
        val total = if (duration > 0) elapsed(duration) else "--:--"
        BoxWithConstraints(M.fillMaxSize()) {
            val vertical = maxHeight > maxWidth
            val side = minOf(maxWidth, maxHeight)
            val toggle = active && !busy && data.optBoolean("toggle")
            val command = if (playing) "Pause" else "Play"
            Box(M.align(if (vertical) Alignment.BottomCenter else Alignment.CenterStart)
                .padding(side * .14f).size(side * .72f).background(controlInk, CircleShape)
                .semantics { contentDescription = command }
                .clickable(enabled = toggle) { send(command, "") }, Alignment.Center) {
                Icon(if (playing) "pause" else "play", (side.value * .38f).toInt().coerceIn(10, 32),
                    Color.White.copy(if (toggle) 1f else .5f))
            }
            val space = if (vertical) M.padding(bottom = side * .91f, top = side * .14f)
                        else M.padding(start = side * .91f, end = side * .14f)
            Box(space.fillMaxSize().semantics {
                contentDescription = "Playback position"
                stateDescription = "$time / $total"
                progressBarRangeInfo = ProgressBarRangeInfo(fraction, 0f..1f)
                if (!canSeek) disabled() else setProgress {
                    commit("seek", ((it.coerceIn(0f, 1f) * duration).toLong() * 1000).toString())
                    true
                }
            }.pointerInput(canSeek, duration, vertical) {
                if (canSeek) awaitEachGesture {
                    val down = awaitFirstDown(false, PointerEventPass.Initial)
                    fun update(point: Offset) {
                        val axis = if (vertical) size.height - point.y else point.x
                        val pad = (if (vertical) size.width * .28f else size.height * .13f)
                        val length = if (vertical) size.height else size.width
                        preview = ((axis - pad) / (length - 2 * pad).coerceAtLeast(1f)).coerceIn(0f, 1f)
                    }
                    down.consume()
                    update(down.position)
                    try {
                        while (true) {
                            val p = awaitPointerEvent(PointerEventPass.Initial).changes.singleOrNull() ?: break
                            if (p.id != down.id || p.isConsumed) break
                            p.consume()
                            update(p.position)
                            if (!p.pressed) {
                                commit("seek", ((preview!! * duration).toLong() * 1000).toString())
                                break
                            }
                        }
                    } finally { preview = null }
                }
            }) {
                Canvas(M.fillMaxSize()) {
                    val d = if (vertical) size.width else size.height
                    val pad = d * (if (vertical) .28f else .13f)
                    fun point(f: Float) = if (vertical)
                        Offset(d / 2, size.height - pad - f * (size.height - 2 * pad))
                    else Offset(pad + f * (size.width - 2 * pad), d * .38f)
                    drawLine(controlInk.copy(.7f), point(0f), point(1f), d * .22f, StrokeCap.Round)
                    drawLine(accent, point(0f), point(fraction), d * .22f, StrokeCap.Round)
                    drawCircle(Color.White, d * .085f, point(fraction))
                }
                val textSize = (side.value * .145f).toInt().coerceIn(6, 15)
                @Composable fun stamp(text: String, align: Alignment) {
                    Txt(text, textSize, Color.White, mono, M.align(align)
                        .background(controlInk, CircleShape).padding(horizontal = side * .035f))
                }
                if (vertical) {
                    stamp(total, Alignment.TopCenter)
                    stamp(time, Alignment.BottomCenter)
                } else Row(M.fillMaxWidth().align(Alignment.BottomCenter).padding(bottom = side * .14f),
                    horizontalArrangement = Arrangement.SpaceBetween) {
                    Txt(time, textSize, Color.White, mono, M.background(controlInk, CircleShape).padding(horizontal = side * .025f))
                    Txt(total, textSize, Color.White, mono, M.background(controlInk, CircleShape).padding(horizontal = side * .025f))
                }
            }
        }
    }
}
