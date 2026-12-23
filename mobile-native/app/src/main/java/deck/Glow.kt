package deck

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.dp

val glowPalette = Dark.copy(
    bg = Color(0xff030304), panel = Color(0xff17171b), raised = Color(0xff29282e),
    text = Color.White, muted = Color(0xffdedde3), red = Color(0xfff4ff00),
    green = Color(0xfff4ff00), style = AppTheme.Glow,
)

private val fields = listOf(
    listOf(0x122e16, 0x367326, 0xa78a51, 0xed8871, 0xffb5a6),
    listOf(0x141602, 0x393f00, 0x748100, 0xc1d701, 0x546400),
    listOf(0x621f27, 0x823731, 0x9e6142, 0xbd976c, 0x644737),
    listOf(0x250921, 0x630537, 0xad0c50, 0xdc1263, 0xff82ba),
    listOf(0xff9d9b, 0xdb002f, 0x80022b, 0x44032c, 0x170c20),
    listOf(0x0c0d21, 0x061753, 0x0038b9, 0x2277ff, 0xe7c3fa),
    listOf(0x101520, 0x153633, 0x116a59, 0x00ac85, 0x84ffcd),
    listOf(0x152455, 0x403159, 0x863538, 0xc44326, 0xff9169),
).map { colors -> colors.map { Color(it or 0xff000000.toInt()) } }

fun Modifier.glowCard(index: Int, selected: Boolean = false, dim: Boolean = false): Modifier {
    val shape = RoundedCornerShape(16.dp)
    val key = index.mod(fields.size)
    val colors = fields[key]
    return clip(shape).drawWithCache {
        val brush = if (key == 4) Brush.verticalGradient(colors)
            else Brush.radialGradient(colors, radius = size.maxDimension * .68f)
        val shade = Brush.verticalGradient(listOf(Color.Black.copy(.34f), Color.Transparent),
            endY = size.height * .4f)
        onDrawBehind {
            drawRect(brush)
            drawRect(shade)
            if (dim) drawRect(Color.Black.copy(.45f))
        }
    }.border(if (selected) 2.dp else 1.dp,
        if (selected) glowPalette.red else Color.White.copy(.18f), shape)
}
