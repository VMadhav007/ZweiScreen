package deck

import android.graphics.BitmapFactory
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

internal val widgetWallpapers = mapOf(
    "gingham_stars" to R.drawable.widget_gingham_stars,
    "haze" to R.drawable.widget_haze,
    "starlight" to R.drawable.widget_starlight,
    "blue_flame" to R.drawable.widget_blue_flame,
    "ripple" to R.drawable.widget_ripple,
    "clouds" to R.drawable.widget_clouds,
    "cherries" to R.drawable.widget_cherries,
    "plaid_stars" to R.drawable.widget_plaid_stars,
    "star_spiral" to R.drawable.widget_star_spiral,
    "flight" to R.drawable.widget_flight,
    "daisy_check" to R.drawable.widget_daisy_check,
    "pink_cherries" to R.drawable.widget_pink_cherries,
    "citrus_berry" to R.drawable.widget_citrus_berry,
    "argyle_stars" to R.drawable.widget_argyle_stars,
)

internal fun widgetBackground(action: String, key: String): String = when (action) {
    "", "Open Clock", "Time", "Date", "Media", "Open Media", "Media library",
    "Now playing", "Open Music" -> "default"
    else -> if (key == "gingham" || key in widgetWallpapers) key else "default"
}

// Each page owns just the artwork it uses, even if many controls use the same print.
@Composable
internal fun widgetImages(tiles: List<DeckTile>): Map<String, ImageBitmap> {
    return backgroundImages(remember(tiles) { tiles.map { it.widgetBackground } })
}

@Composable
internal fun backgroundImages(backgrounds: List<String>): Map<String, ImageBitmap> {
    val resources = LocalContext.current.resources
    val keys = remember(backgrounds) { backgrounds.distinct().filter { it in widgetWallpapers } }
    if (keys.isEmpty()) return emptyMap()
    val images by produceState<Map<String, ImageBitmap>>(emptyMap(), keys) {
        value = withContext(Dispatchers.IO) {
            keys.associateWith { key ->
                BitmapFactory.decodeResource(resources, widgetWallpapers.getValue(key)).asImageBitmap()
            }
        }
    }
    return images
}

internal val controlInk = Color(0xff293140)

internal fun Modifier.controlPattern(photo: ImageBitmap?, slider: Boolean): Modifier =
    drawWithCache {
        if (photo != null) {
            val scale = maxOf(size.width / photo.width, size.height / photo.height)
            val target = IntSize((scale * photo.width).roundToInt(), (scale * photo.height).roundToInt())
            val offset = IntOffset(((size.width - target.width) / 2).roundToInt(),
                ((size.height - target.height) / 2).roundToInt())
            onDrawBehind {
                drawImage(photo, dstOffset = offset, dstSize = target)
                if (slider) drawRect(Color(0x33111927))
            }
        } else {
            val check = (size.minDimension / 12f).coerceAtLeast(1f)
            val thread = Color(0xffe8e4dd).copy(alpha = .20f)
            onDrawBehind {
                drawRect(Color(0xc0445064))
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
            }
        }
    }

internal fun controlColor(background: String) = when (background) {
    "ripple", "clouds", "cherries", "plaid_stars", "star_spiral", "daisy_check",
    "pink_cherries", "citrus_berry" -> controlInk
    else -> Color.White
}

@Composable
internal fun ControlContent(icon: String, value: String, label: String, ink: Color,
                            selected: Boolean, enabled: Boolean) {
    BoxWithConstraints(M.fillMaxSize(), Alignment.Center) {
        val side = minOf(maxWidth, maxHeight)
        val wide = maxWidth > maxHeight * 1.6f
        val color = if (enabled) ink else ink.copy(.5f)
        @Composable fun symbol() {
            if (value.isEmpty()) Icon(icon, (side.value * .36f).toInt().coerceIn(10, 38), color)
            else Txt(value, (side.value * .24f).toInt().coerceIn(9, 30), color, mono)
        }
        @Composable fun caption() {
            Txt(label, (side.value * .15f).toInt().coerceIn(8, 15), color)
        }
        val gap = minOf(side * .05f, 6.dp)
        if (wide) Row(M.padding(horizontal = side * .1f), Arrangement.spacedBy(gap),
            Alignment.CenterVertically) { symbol(); caption() }
        else Column(M.padding(horizontal = side * .06f), Arrangement.spacedBy(gap),
            Alignment.CenterHorizontally) { symbol(); caption() }
        if (selected) Spacer(M.align(Alignment.BottomCenter).padding(bottom = side * .09f)
            .size(minOf(24.dp, side * .3f), 2.dp).background(color))
    }
}
