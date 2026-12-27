package deck

import android.content.res.Resources
import android.graphics.BitmapFactory
import java.lang.ref.WeakReference
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.platform.LocalDensity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

internal val widgetWallpapers = mapOf(
    "bg3" to R.drawable.widget_bg3,
    "bg4" to R.drawable.widget_bg4,
    "bg5" to R.drawable.widget_bg5,
    "bg6" to R.drawable.widget_bg6,
    "bg7" to R.drawable.widget_bg7,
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

// Serialize resource decodes to bound peak memory and share live images across pages.
// Only bundled drawable IDs are cached. Leaving a page releases its strong references.
private val decodeLock = Mutex()
private val decodedWidgets = mutableMapOf<Pair<Int, Int>, WeakReference<ImageBitmap>>()
private val widgetSizes = mutableMapOf<Int, Pair<Int, Int>>()

private suspend fun widgetBitmap(resources: Resources, id: Int, width: Int, height: Int) =
    withContext(Dispatchers.IO) {
        decodeLock.withLock {
            val options = BitmapFactory.Options()
            val (w, h) = widgetSizes.getOrPut(id) {
                options.inJustDecodeBounds = true
                BitmapFactory.decodeResource(resources, id, options)
                options.inJustDecodeBounds = false
                options.outWidth to options.outHeight
            }
            var sample = 1
            while (w / (sample * 2) >= width.coerceAtLeast(1) &&
                   h / (sample * 2) >= height.coerceAtLeast(1)) sample *= 2
            options.inSampleSize = sample
            val key = id to options.inSampleSize.coerceAtLeast(1)
            decodedWidgets[key]?.get() ?: BitmapFactory.decodeResource(resources, id, options)
                .asImageBitmap().also { decodedWidgets[key] = WeakReference(it) }
        }
    }

@Composable
internal fun widgetImage(id: Int?, width: Dp, height: Dp): ImageBitmap? {
    if (id == null) return null
    val resources = LocalContext.current.resources
    val density = LocalDensity.current
    val w = with(density) { width.roundToPx() }
    val h = with(density) { height.roundToPx() }
    return key(id) {
        produceState<ImageBitmap?>(null, w, h) {
            value = widgetBitmap(resources, id, w, h)
        }.value
    }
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
    "pink_cherries", "citrus_berry", "bg4", "bg5", "bg6", "bg7" -> controlInk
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
