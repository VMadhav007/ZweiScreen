package deck

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

// Native actions that don't have a counterpart in the demo.
internal val utilityPaths = mapOf(
    "map-pin" to "M20 10Q20 15 12 22Q4 15 4 10a8 8 0 1 1 16 0zM15 10a3 3 0 1 1-6 0a3 3 0 1 1 6 0",
    "palette" to "M12 2a10 10 0 1 0 0 20q3 0 2-3t2-4h2q4 0 4-4Q21 2 12 2zM7 9h.5M11 6h.5M16 7h.5M6 14h.5",
    "lyrics" to "M3 5h9M3 10h7M3 15h5M16 17V5l5 2M16 17a3 3 0 1 1-6 0a3 3 0 1 1 6 0",
    "refresh" to "M20 10a8 8 0 1 0-1 7M20 4v6h-6",
    "note" to "M4 3h16v12l-6 6H4zM14 21v-6h6M8 8h8M8 11h5",
    "display-spark" to "M3 5h11M3 5v13h18v-6M9 21h6M18 2v8m-4-4h8",
    "crosshair" to "M20 12a8 8 0 1 1-16 0 8 8 0 1 1 16 0M12 1v7m0 8v7M1 12h7m8 0h7",
    "target-lock" to "M3 8V3h5m8 0h5v5m0 8v5h-5M8 21H3v-5M16 12a4 4 0 1 1-8 0 4 4 0 1 1 8 0",
    "checkered-flag" to "M4 22V3h16v12H4M4 9h16M9 3v12m6-12v12",
    "chess-rook" to "M4 3h3v4h3V3h4v4h3V3h3v7l-3 3v4l3 4H4l3-4v-4l-3-3zM7 13h10M7 17h10",
    "arcade-ship" to "M2 20l10-17 10 17-10-4zM12 18v4",
    "gamepad" to "M3 18Q1 6 7 6h10q6 0 4 12l-5-3H8zM6 11h5m-2-2v4m6-3h1m1 2h1",
    "calibration" to "M3 4h18v16H3zM7 7v10M12 7v10M17 7v10",
    "scan" to "M3 9V3h6M15 3h6v6M3 15v6h6m6 0h6v-6M2 12h20",
    "hash" to "M9 3L6 21m12-18-3 18M3 9h18M3 15h18",
    "sun" to "M17 12a5 5 0 1 1-10 0 5 5 0 1 1 10 0M12 1v3m0 16v3M1 12h3m16 0h3M4 4l2 2m12 12 2 2M4 20l2-2M18 6l2-2",
    "moon" to "M20 16A9 9 0 0 1 8 4a9 9 0 1 0 12 12Z",
    "cpu" to "M5 5h14v14H5zM9 9h6v6H9zM9 2v3m6-3v3M9 19v3m6-3v3M2 9h3m-3 6h3M19 9h3m-3 6h3",
    "layers" to "M2 8l10-5 10 5-10 5zM2 12l10 5 10-5M2 16l10 5 10-5",
    "server" to "M3 4h18v6H3zM3 14h18v6H3zM6 7h2m-2 10h2",
    "x" to "M5 5l14 14M19 5L5 19",
    "stop-circle" to "M22 12a10 10 0 1 1-20 0 10 10 0 1 1 20 0M9 9h6v6H9z",
    "more" to "M4 12h1m6.5 0h1M19 12h1",
    "check" to "M3 12l6 6L21 5",
    "skip-back" to "M5 4v16M19 5L8 12l11 7z",
    "skip-forward" to "M19 4v16M5 5l11 7-11 7z",
    "pause" to "M7 4h3v16H7zM14 4h3v16h-3z",
    "volume-2" to "M3 9h4l5-5v16l-5-5H3zM15 9q3 3 0 6M18 5q7 7 0 14",
    "file-text" to "M5 2h9l5 5v15H5zM14 2v6h5M8 12h8M8 16h6",
    "edit-3" to "M4 16L17 3l4 4L8 20H4zM14 6l4 4M12 21h9",
)

internal fun AppTheme.glyphs() = when (this) {
    AppTheme.Glow, AppTheme.Luna -> lunaPaths
    AppTheme.Pace -> pacePaths
    AppTheme.Aura -> auraPaths
    AppTheme.Block -> blockPaths
    AppTheme.Purple, AppTheme.Orange -> cutPaths
    AppTheme.Light -> lightPaths
    AppTheme.Dark -> emptyMap()
}

private fun pixelGlyph(rows: String): Path = Path().apply {
    rows.chunked(2).forEachIndexed { y, row ->
        val bits = row.toInt(16)
        for (x in 0..6) if (bits and (64 shr x) != 0)
            addRect(Rect(Offset(x * 3f + 1.5f, y * 3f + 1.5f), Size(3f, 3f)))
    }
}

@Composable
internal fun ThemeIcon(theme: AppTheme, name: String, size: Int, color: Color, badge: Boolean) {
    val data = theme.glyphs()[name] ?: utilityPaths[name] ?: theme.glyphs().getValue("grid")
    val bitmap = theme == AppTheme.Block && name in blockPaths
    val path = remember(data, bitmap) {
        if (bitmap) pixelGlyph(data) else PathParser().parsePathString(data).toPath()
    }
    val disc = badge && theme == AppTheme.Pace
    Spacer(M.size(size.dp).drawWithCache {
        val round = theme in listOf(AppTheme.Glow, AppTheme.Luna, AppTheme.Light, AppTheme.Purple, AppTheme.Orange)
        val width = when (theme) {
            AppTheme.Aura -> 1.15f
            AppTheme.Glow -> 1.4f
            AppTheme.Luna -> 1.65f
            AppTheme.Pace -> 1.9f
            AppTheme.Light -> 1.45f
            AppTheme.Block -> 2.8f
            else -> 2.1f
        }
        val pen = Stroke(if (name == "more") width + 1 else width,
            cap = if (round) StrokeCap.Round else StrokeCap.Square,
            join = if (round) StrokeJoin.Round else StrokeJoin.Miter)
        onDrawBehind {
            if (disc) drawCircle(Color(0xff102334))
            val factor = this.size.minDimension / 24f
            scale(factor, factor, Offset.Zero) {
                if (disc) scale(.68f, .68f, Offset(12f, 12f)) { drawPath(path, color, style = pen) }
                else drawPath(path, color, style = if (bitmap) Fill else pen)
            }
        }
    })
}
