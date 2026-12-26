package deck

import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp

@Composable
internal fun currentClockInk(): Color {
    val saved = Pref.current["ink"]
    val index = saved?.toIntOrNull() ?: 0
    return hexInk(saved) ?: clockColor(index, if (index == 13) C.red else inks.getOrElse(index) { C.text })
}

internal fun pickerFraction(position: Float, span: Int) =
    (position / span.coerceAtLeast(1)).coerceIn(0f, 1f)

private fun Modifier.pick(move: (Float, Float) -> Unit) = pointerInput(Unit) {
    awaitEachGesture {
        var point = awaitFirstDown()
        val id = point.id
        while (!point.isConsumed) {
            point.consume()
            move(pickerFraction(point.position.x, size.width), pickerFraction(point.position.y, size.height))
            if (!point.pressed) break
            point = awaitPointerEvent().changes.firstOrNull { it.id == id } ?: break
        }
    }
}

internal fun clockHexInput(input: String): String? {
    val digits = input.trim().removePrefix("#")
    if (digits.length != 6 || digits.any { it !in "0123456789abcdefABCDEF" }) return null
    return "#" + digits.uppercase()
}

@Composable
internal fun ClockColorPicker(done: () -> Unit) {
    val vm = VM.current
    val bridge = Link.current
    val initial = currentClockInk()
    val hsv = remember { FloatArray(3).also { android.graphics.Color.colorToHSV(initial.toArgb(), it) } }
    var hue by rememberSaveable { mutableFloatStateOf(hsv[0]) }
    var saturation by rememberSaveable { mutableFloatStateOf(hsv[1]) }
    var value by rememberSaveable { mutableFloatStateOf(hsv[2]) }
    val color = Color.hsv(hue, saturation, value)
    val hex = "#%06X".format(color.toArgb() and 0xffffff)
    var draft by rememberSaveable { mutableStateOf<String?>(null) }
    val input = draft ?: hex
    val validHex = clockHexInput(input)
    val spectrum = remember { Brush.horizontalGradient((0..6).map { Color.hsv(it * 60f, 1f, 1f) }) }
    val shape = RoundedCornerShape(12.dp)
    Row(M.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Column(M.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Canvas(M.fillMaxWidth().height(120.dp).clip(shape)
                .semantics { contentDescription = "Saturation and brightness" }
                .pick { x, y -> draft = null; saturation = x; value = 1f - y }) {
                drawRect(Brush.horizontalGradient(listOf(Color.White, Color.hsv(hue, 1f, 1f))))
                drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black)))
                val point = Offset(size.width * saturation, size.height * (1f - value))
                drawCircle(Color.Black, 8.dp.toPx(), point, style = Stroke(4.dp.toPx()))
                drawCircle(Color.White, 8.dp.toPx(), point, style = Stroke(2.dp.toPx()))
            }
            Canvas(M.fillMaxWidth().height(36.dp).clip(shape).background(spectrum)
                .semantics {
                    contentDescription = "Hue"
                    progressBarRangeInfo = ProgressBarRangeInfo(hue, 0f..360f)
                    setProgress { draft = null; hue = it.coerceIn(0f, 360f); true }
                }.pick { x, _ -> draft = null; hue = x * 360f }) {
                val x = (size.width - 12.dp.toPx()) * hue / 360f + 6.dp.toPx()
                drawLine(Color.Black, Offset(x, 0f), Offset(x, size.height), 7.dp.toPx())
                drawLine(Color.White, Offset(x, 0f), Offset(x, size.height), 4.dp.toPx())
            }
        }
        Column(M.width(132.dp), Arrangement.spacedBy(5.dp), Alignment.CenterHorizontally) {
            Box(M.fillMaxWidth().height(44.dp).background(color, shape)
                .border(1.dp, C.text.copy(.4f), shape))
            Field("Hex", input, placeholder = "#RRGGBB") { text ->
                draft = text
                val rgb = hexInk(clockHexInput(text)) ?: return@Field
                val components = FloatArray(3)
                android.graphics.Color.colorToHSV(rgb.toArgb(), components)
                hue = components[0]
                saturation = components[1]
                value = components[2]
            }
            Key("Apply", "check", enabled = validHex != null, m = M.fillMaxWidth()) {
                vm.setClockColor(bridge, validHex ?: return@Key)
                done()
            }
        }
    }
}
