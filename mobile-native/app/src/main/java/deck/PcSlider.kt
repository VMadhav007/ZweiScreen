package deck

import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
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
    BoxWithConstraints(M.fillMaxSize().clip(CircleShape).background(Color(0xc0445064))
        .border(1.dp, Color.White.copy(.16f), CircleShape)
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
            // Crossing translucent strips give both orientations the same gingham weave.
            val check = (d / 12f).coerceAtLeast(1f)
            val thread = Color(0xffe8e4dd).copy(alpha = .20f)
            var start = 0f
            while (start < size.width) {
                drawRect(thread, Offset(start, 0f), Size(check, size.height))
                start += check * 2
            }
            start = 0f
            while (start < size.height) {
                drawRect(thread, Offset(0f, start), Size(size.width, check))
                start += check * 2
            }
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
            .padding(side * .14f).size(side * .72f).background(Color(0xff293140), CircleShape),
            Alignment.Center) {
            if (drag != null || !enabled) Txt(if (enabled) "${(value * 100).roundToInt()}" else "—",
                (side.value * .23f).toInt().coerceIn(9, 18), Color.White, mono)
            else Icon(icon, (side.value * .38f).toInt().coerceIn(12, 32), Color.White)
        }
    }
}
