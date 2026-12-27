package deck

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import kotlin.math.min

private val lunaTiles = listOf(0xffc28aff,0xffeafa69,0xfff5faff,0xfff5faff,0xffeafa69,0xffc28aff)
private val paceTiles = listOf(0xffc6ff32,0xffbbf6e4,0xffffd8f3,0xff5bb5e6,0xffffd8f3,0xff5bb5e6,0xffc6ff32,0xffbbf6e4)
internal val Palette.modern get() = style == AppTheme.Glow || style == AppTheme.Luna || style == AppTheme.Pace || style == AppTheme.Aura || style == AppTheme.Block
internal val Palette.styled get() = modern || cut
internal val Palette.pop get() = when(style) {
    AppTheme.Orange -> Color(0xff592919)
    AppTheme.Glow -> red
    AppTheme.Luna -> Color(0xffeafa69)
    AppTheme.Pace -> Color(0xffc6ff32)
    AppTheme.Aura -> Color.White
    AppTheme.Block -> Color(0xffd6ff00)
    else -> highlight
}
internal val Palette.nav get() = when(style) {
    AppTheme.Luna -> Color(0xff303033)
    AppTheme.Pace -> Color(0xff5ab5e4)
    AppTheme.Aura, AppTheme.Block -> Color(0xff101012)
    else -> panel
}
internal val Palette.navInk get() = when(style) {
    AppTheme.Luna, AppTheme.Aura, AppTheme.Block -> Color.White
    else -> text
}
internal fun Palette.tile(index: Int, active: Boolean = false): Color = when(style) {
    AppTheme.Orange, AppTheme.Glow -> if (active) pop else panel
    AppTheme.Luna -> if (active) pop else Color(lunaTiles[index % lunaTiles.size])
    AppTheme.Pace -> if (active) pop else Color(paceTiles[index % paceTiles.size])
    AppTheme.Aura -> if (active) Color(0xfffffa88) else Color(0x65000000)
    AppTheme.Block -> if (active) Color.Black else if (index % 3 == 2) Color(0xd8c4e6ff) else pop
    else -> if (active) mint else panel
}
internal fun Palette.tileInk(active: Boolean = false) = when(style) {
    AppTheme.Aura -> if (active) Color.Black else Color.White
    AppTheme.Block -> if (active) pop else Color.Black
    AppTheme.Luna, AppTheme.Pace -> Color(0xff111421)
    else -> text
}

internal fun Palette.radioTile(name: String) =
    (style == AppTheme.Luna || style == AppTheme.Pace) && (name == "Wi-Fi" || name == "Bluetooth")

internal val radioFill = Color(0xff102334)

private val Size.lunaRadius get() = min(width * .105f, height * .19f)

private val lunaShape = GenericShape { size, _ ->
    val r = size.lunaRadius
    val center = Offset(size.width - r, r)
    val notch = 1.29f * r
    // Three tangent quarter circles keep the gap constant around the arrow.
    moveTo(0f, 0f)
    lineTo(center.x - notch - r, 0f)
    arcTo(Rect(center - Offset(notch + r, 0f), r), -90f, 90f, false)
    arcTo(Rect(center, notch), 180f, -90f, false)
    arcTo(Rect(center + Offset(0f, notch + r), r), -90f, 90f, false)
    lineTo(size.width, size.height)
    lineTo(0f, size.height)
    close()
}
private val paceShape = GenericShape { size, _ ->
    val w = size.width
    val h = size.height
    val x = w / 2
    val r = min(h * .095f, w * .075f)
    moveTo(0f, 0f); lineTo(x-2*r,0f)
    cubicTo(x-r,0f,x-2*r,r,x-r,r); lineTo(x+r,r)
    cubicTo(x+2*r,r,x+r,0f,x+2*r,0f)
    lineTo(w,0f); lineTo(w,h); lineTo(x+2*r,h)
    cubicTo(x+r,h,x+2*r,h-r,x+r,h-r); lineTo(x-r,h-r)
    cubicTo(x-2*r,h-r,x-r,h,x-2*r,h)
    lineTo(0f,h); close()
}
private val blockShape = GenericShape { size, _ ->
    val w = size.width
    val h = size.height
    moveTo(0f,0f); lineTo(.63f*w,0f); lineTo(.63f*w,.12f*h)
    lineTo(.79f*w,.12f*h); lineTo(.79f*w,0f); lineTo(w,0f)
    lineTo(w,h); lineTo(0f,h); close()
}
private val stepShape = GenericShape { size, _ ->
    val w = size.width
    val h = size.height
    moveTo(0f,0f); lineTo(w,0f); lineTo(w,.68f*h); lineTo(.92f*w,.68f*h)
    lineTo(.92f*w,.84f*h); lineTo(.84f*w,.84f*h); lineTo(.84f*w,h)
    lineTo(0f,h); close()
}

internal fun Modifier.themeFrame(p: Palette, fill: Color, folded: Boolean, index: Int): Modifier {
    if (p.style == AppTheme.Glow && folded) return glowCard(index, selected = fill == p.pop)
    if (!folded) return clip(RoundedCornerShape(when(p.style) {
        AppTheme.Block -> 0.dp
        AppTheme.Aura -> 8.dp
        else -> 18.dp
    })).background(fill)
    return when (p.style) {
        AppTheme.Luna -> drawWithCache {
            val r = size.lunaRadius
            val c = Offset(size.width - r, r)
            val a = r * .34f
            val arrow = Path().apply {
                moveTo(c.x-a,c.y+a); lineTo(c.x+a,c.y-a)
                moveTo(c.x-a,c.y-a); lineTo(c.x+a,c.y-a); lineTo(c.x+a,c.y+a)
            }
            onDrawBehind {
                drawCircle(Color(0xff363637), r * .96f, c)
                drawPath(arrow, Color.White, style = Stroke(1.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }.clip(RoundedCornerShape(16.dp, 0.dp, 16.dp, 16.dp)).clip(lunaShape).background(fill)
        AppTheme.Pace -> clip(RoundedCornerShape(14.dp)).clip(paceShape).background(fill)
        AppTheme.Block -> clip(if (index % 3 == 1) stepShape else blockShape).background(fill)
        else -> background(fill).drawWithCache {
            onDrawBehind { drawLine(Color.White.copy(.55f), Offset.Zero, Offset(size.width,0f), 1.dp.toPx()) }
        }
    }
}

// Keep the native grid bounds, rotation and input handling outside the tile contents.
@Composable
internal fun TileContent(index: Int, label: String, icon: String, ink: Color, text: Color,
                         iconSize: Int, labelSize: Int, selected: Boolean = false, useIconInk: Boolean = false) {
    val p = C
    if (!p.modern) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Icon(icon, iconSize, ink)
            Txt(label, labelSize, text)
        }
        return
    }
    BoxWithConstraints(M.fillMaxSize()) {
        val compact = maxHeight < 60.dp || maxWidth < 98.dp
        val pad = if (compact) 4.dp else 9.dp
        val n = minOf(iconSize, (maxHeight.value * .4f).toInt(), (maxWidth.value * .32f).toInt()).coerceAtLeast(10)
        val font = if (compact) 11 else minOf(17, (maxWidth.value / 9).toInt().coerceAtLeast(12))
        if (p.style == AppTheme.Glow) {
            Txt(label, minOf(font, 15), text, m = M.align(Alignment.TopStart).padding(horizontal = pad, vertical = 4.dp))
            Box(M.align(Alignment.Center).padding(top = 14.dp)) { Icon(icon, n, ink) }
            if (selected) Box(M.align(Alignment.BottomEnd).padding(6.dp)) { Icon("check", 14, p.pop) }
            return@BoxWithConstraints
        }
        val radioOn = selected && (icon == "wifi" || icon == "bluetooth") &&
            (p.style == AppTheme.Pace || p.style == AppTheme.Luna)
        if (p.style == AppTheme.Pace) {
            Row(M.align(Alignment.Center).padding(horizontal = pad), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(icon,n,if (useIconInk) ink else if (selected) p.pop else Color.White.copy(ink.alpha),badge = true)
                Column(M.weight(1f,fill=false)) {
                    Txt(label,font,text)
                    if (radioOn) Txt("ON", 10, p.pop, mono)
                }
            }
        } else {
            Row(M.padding(pad), verticalAlignment = Alignment.CenterVertically) {
                Icon(icon,n,ink)
                if (radioOn) Txt("ON", 10, p.pop, mono, M.padding(start = 4.dp))
            }
            if (!compact && p.style != AppTheme.Luna)
                Txt((index+1).toString().padStart(2,'0'),10,text,mono,M.align(Alignment.TopEnd).padding(pad))
            Txt(label,font,text,m = M.align(Alignment.BottomStart).padding(start=pad,end=pad,bottom=pad))
        }
        if (selected && !radioOn) Spacer(M.align(Alignment.BottomCenter).size(20.dp,3.dp).background(text))
    }
}
