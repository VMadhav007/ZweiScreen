package deck

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import kotlin.math.ceil

// Decode enough pixels for the visible crop. A landscape image filling a tall
// tile needs more horizontal pixels than the tile's width alone would suggest.
internal fun decodeSize(source: IntSize, frame: IntSize, fit: Boolean, zoom: Float, limit: Int): IntSize {
    val cap = minOf(1f, limit.toFloat() / maxOf(source.width, source.height))
    val x = frame.width.toFloat() / source.width
    val y = frame.height.toFloat() / source.height
    val scale = if (frame == IntSize.Zero) cap else minOf(cap, zoom * if (fit) minOf(x,y) else maxOf(x,y))
    return IntSize(ceil(source.width * scale).toInt().coerceIn(1, source.width),
        ceil(source.height * scale).toInt().coerceIn(1, source.height))
}

internal data class MediaPlan(val missing: List<Pair<String, String>>, val sources: Set<String>)

internal fun mediaPlan(tiles: List<DeckTile>, library: List<String>, prefs: Map<String, String>): MediaPlan {
    val missing = mutableListOf<Pair<String, String>>()
    var count = 0
    val seen = mutableSetOf<String>()
    val fallback = prefs["media"]?.takeIf { it in library } ?: library.firstOrNull()
    if (fallback != null) for (tile in tiles) {
        if (tile.action != "Media") continue
        val key = "widgetMedia.${tile.widgetId}"
        val id = prefs[key]?.takeIf { it in library } ?: fallback.also { missing.add(key to it) }
        count++
        seen.add(id)
    }
    // Keep one stable composition per selected file even as its viewer count changes.
    return MediaPlan(missing, if (count > 1) seen else emptySet())
}

// A hardware display list can be replayed into different crops without copying
// pixels to the CPU or starting a second video / animated image decoder.
internal class SharedArtwork(val layer: GraphicsLayer) {
    var recorded by mutableStateOf(IntSize.Zero)
    // Retain the largest requested decode only while this file is on screen.
    // Removing one viewer must not restart the remaining animated image.
    var frame by mutableStateOf(IntSize.Zero)
        private set

    @Composable
    fun Draw(fit: Boolean, crop: MediaCrop?) {
        val zoom = crop?.zoom ?: 1f
        var bounds by remember { mutableStateOf(IntSize.Zero) }
        LaunchedEffect(bounds, zoom) {
            if (bounds != IntSize.Zero) frame = IntSize(
                maxOf(frame.width, ceil(bounds.width * zoom).toInt()),
                maxOf(frame.height, ceil(bounds.height * zoom).toInt()))
        }
        Spacer(M.fillMaxSize().onSizeChanged { bounds = it }.clipToBounds().drawWithContent {
            val src = recorded
            if (src == IntSize.Zero) return@drawWithContent
            val x = size.width / src.width
            val y = size.height / src.height
            val scale = if (fit && crop == null) minOf(x, y) else maxOf(x, y) * (crop?.zoom ?: 1f)
            withTransform({
                translate((size.width - src.width * scale) * (crop?.x ?: .5f),
                    (size.height - src.height * scale) * (crop?.y ?: .5f))
                scale(scale, scale, Offset.Zero)
            }) { drawLayer(layer) }
        })
    }
}

@Composable
internal fun sharedArtwork(ids: Set<String>, active: Boolean): Map<String, SharedArtwork> {
    if (ids.isEmpty()) return emptyMap()
    val sources = mutableMapOf<String, SharedArtwork>()
    for (id in ids) key(id) {
        val layer = rememberGraphicsLayer()
        val source = remember(layer) { SharedArtwork(layer) }
        sources[id] = source
        var aspect by remember { mutableFloatStateOf(1f) }
        val frame = source.frame
        if (frame != IntSize.Zero) {
            // Avoid a page-sized video texture for each small tile. Keep the full source
            // aspect so each viewer can apply its own crop without an intermediate copy.
            val width = with(LocalDensity.current) { maxOf(frame.width.toFloat(), frame.height * aspect).toDp() }
            Box(M.widthIn(max = width).aspectRatio(aspect).drawWithContent {
                layer.record { this@drawWithContent.drawContent() }
                source.recorded = layer.size
            }) {
                Artwork(id, active, muted = true, frame = frame, onAspect = { aspect = it })
            }
        }
    }
    return sources
}
