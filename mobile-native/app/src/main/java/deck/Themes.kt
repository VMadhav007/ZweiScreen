package deck

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

enum class AppTheme {
    Dark, Light, Purple, Orange, Luna, Pace, Aura, Block, Glow;

    companion object {
        val available = listOf(Dark, Purple, Orange, Block)
        fun from(prefs: Map<String, String>): AppTheme =
            available.firstOrNull { it.name == prefs["theme"] }
                ?: Dark
    }
}

private fun cutPalette(background: Color) = Light.copy(
    bg = background,
    panel = Color.White,
    raised = Color(0xfff6f4f8),
    line = Color(0xffdfdce4),
    edge = Color(0xff86828b),
    text = Color(0xff100d13),
    muted = Color(0xff46404b),
    red = Color(0xff28152d),
    green = Color(0xff075b3d),
    cut = true,
)

private val purple = cutPalette(Color(0xffac6bff))
private val orange = Dark.copy(
    style = AppTheme.Orange,
    cut = true,
    bg = Color(0xff100f0e),
    panel = Color(0xff242220),
    raised = Color(0xff35312e),
    line = Color(0xff49413c),
    edge = Color(0xff988a80),
    text = Color(0xfffff5ed),
    muted = Color(0xffc5b9b1),
    red = Color(0xffff7951),
)
val highlight = Color(0xfffff579)
val mint = Color(0xffbafad9)

private val luna = Dark.copy(style = AppTheme.Luna, bg = Color(0xff19191a), panel = Color(0xff303033),
    raised = Color(0xff444348), red = Color(0xffeafa69), green = Color(0xffeafa69))
private val pace = Dark.copy(style = AppTheme.Pace, bg = Color(0xff102334), panel = Color(0xff20394d),
    raised = Color(0xff365268), red = Color(0xffc6ff32), green = Color(0xffbbf6e4))
private val aura = Dark.copy(style = AppTheme.Aura, bg = Color(0xff0b0b0c), panel = Color(0xff141418),
    raised = Color(0xff34343a), red = Color(0xffffef78), green = Color(0xffffef78))
private val block = Light.copy(style = AppTheme.Block, bg = Color(0xffcddab7), panel = Color(0xffd6ff00),
    raised = Color(0xffbce4ff), red = Color.Black, text = Color.Black, muted = Color(0xff182a32))

val AppTheme.palette: Palette
    get() = when (this) {
        AppTheme.Dark -> Dark
        AppTheme.Glow -> glowPalette
        AppTheme.Light -> Light
        AppTheme.Purple -> purple
        AppTheme.Orange -> orange
        AppTheme.Luna -> luna
        AppTheme.Pace -> pace
        AppTheme.Aura -> aura
        AppTheme.Block -> block
    }

// The original themes use dark hardware panels even in light mode.
val hardware: Palette
    @Composable get() = if (C.styled) C else Dark

fun Modifier.cutCard(fill: Color, palette: Palette, folded: Boolean): Modifier =
    clip(RoundedCornerShape(10.dp)).background(fill).drawWithCache {
        val w = size.width
        val fold = minOf(w * .24f, size.height * .39f, 36.dp.toPx())
        val corner = Path().apply {
            moveTo(w - fold, 0f)
            lineTo(w, 0f)
            lineTo(w, fold * .76f)
            close()
        }
        val darkOrange = palette.style == AppTheme.Orange
        val accent = if (darkOrange) palette.red else palette.bg
        val tint = lerp(if (darkOrange) palette.panel else Color.White, accent, .45f)
        onDrawBehind {
            if (folded) {
                drawPath(corner, tint)
                drawLine(accent, Offset(w - fold, 0f), Offset(w, fold * .76f), 2.dp.toPx())
            }
        }
    }

@Composable
fun Themes(close: () -> Unit) {
    val vm = VM.current
    val current = AppTheme.from(Pref.current)
    Sheet("Themes", close) {
        Column(M.fillMaxWidth().selectableGroup(), Arrangement.spacedBy(6.dp)) {
            AppTheme.available.chunked(2).forEach { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    pair.forEach { choice ->
                        val selected = choice == current
                        val palette = choice.palette
                        Row(
                            M.weight(1f).height(46.dp)
                                .frame(if (selected) C.raised else C.panel, if (selected) C.red else C.line)
                                .selectable(selected, role = Role.RadioButton) {
                                    vm.save("theme" to choice.name)
                                    close()
                                }
                                .padding(horizontal = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(M.size(24.dp).background(if (choice == AppTheme.Orange) palette.red else palette.bg, CircleShape), Alignment.Center) {
                                if (choice == AppTheme.Block) androidx.compose.foundation.Image(
                                    androidx.compose.ui.res.painterResource(R.drawable.block_hazeglow), null,
                                    M.fillMaxSize().clip(CircleShape), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
                                else if (palette.modern) Spacer(M.size(14.dp).background(palette.tile(0), CircleShape))
                            }
                            Txt(choice.name, 17, m = M.weight(1f))
                            if (selected) Icon("check", 20, C.red)
                        }
                    }
                }
            }
        }
    }
}
