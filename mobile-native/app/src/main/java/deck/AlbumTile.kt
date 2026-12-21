package deck

import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import org.json.JSONObject

internal fun musicSwipe(dx: Float, threshold: Float): String? = when {
    dx >= threshold -> "Next"
    dx <= -threshold -> "Previous"
    else -> null
}

@Composable
internal fun AlbumTile(data: JSONObject, accent: Color, label: String, launch: Boolean,
                       busy: Boolean, command: (String) -> Unit) {
    val playing = data.s("status") == "Playing"
    val title = data.s("title").ifBlank { label.ifBlank { "Music" } }
    val toggle = if (playing) "Pause" else "Play"
    val send by rememberUpdatedState(command)
    var travel by remember { mutableFloatStateOf(0f) }
    val art = data.s("art")
    val previous = data.optBoolean("previous")
    val next = data.optBoolean("next")
    // Claim horizontal gestures inside the cover before the outer page pager.
    val gesture = M.pointerInput(data.s("track"), busy, previous, next) {
        if (busy) return@pointerInput
        val threshold = (size.width * .23f).coerceIn(24.dp.toPx(), 64.dp.toPx())
        try {
            awaitEachGesture {
                val down = awaitFirstDown(false, PointerEventPass.Initial)
                var dragging = false
                travel = 0f
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val p = event.changes.singleOrNull() ?: break
                    if (p.id != down.id || p.isConsumed) break
                    val delta = p.position - down.position
                    if (!dragging) {
                        if (!p.pressed) break
                        if (delta.getDistance() < viewConfiguration.touchSlop) continue
                        if (abs(delta.y) >= abs(delta.x)) break
                        dragging = true
                    }
                    p.consume()
                    travel = (delta.x / threshold).coerceIn(-1f, 1f)
                    if (!p.pressed) {
                        when (musicSwipe(delta.x, threshold)) {
                            "Next" -> if (next) send("Next")
                            "Previous" -> if (previous) send("Previous")
                        }
                        break
                    }
                }
                travel = 0f
            }
        } finally { travel = 0f }
    }
    BoxWithConstraints(M.fillMaxSize().clipToBounds().then(gesture)
        .clickable(enabled = !busy && (launch || data.optBoolean("toggle"))) {
            send(if (launch) "Open Music" else toggle)
        }.semantics {
            contentDescription = "$title, " + data.s("artist")
            customActions = buildList {
                if (next && !busy) add(CustomAccessibilityAction("Next track") { send("Next"); true })
                if (previous && !busy) add(CustomAccessibilityAction("Previous track") { send("Previous"); true })
            }
        }) {
        Texture()
        Box(M.fillMaxSize().graphicsLayer { translationX = travel * size.width * .12f }, Alignment.Center) {
            Icon("music", 32, accent)
            key(art) { Cover(art, M.fillMaxSize()) }
        }
        Spacer(M.matchParentSize().background(Brush.verticalGradient(
            listOf(Color.Transparent, Color.Black.copy(.85f)))))
        val compact = maxWidth < 125.dp
        val tall = maxHeight >= 96.dp
        val status = when {
            travel > .2f -> "skip-forward"
            travel < -.2f -> "skip-back"
            playing -> "pause"
            else -> "play"
        }
        Box(M.align(if (compact) Alignment.TopEnd else Alignment.BottomEnd)
            .padding(6.dp).size(if (compact) 23.dp else 31.dp).clip(CircleShape).background(accent),
            Alignment.Center) {
            Icon(status, if (compact) 12 else 16, if (accent.luminance() > .35f) Color.Black else Color.White)
        }
        Column(M.align(Alignment.BottomStart).padding(start = 8.dp, bottom = 6.dp,
            end = if (compact) 6.dp else 42.dp)) {
            Txt(title, if (compact) 11 else 14, Color.White)
            if (tall && data.s("artist").isNotBlank()) Txt(data.s("artist"), 11, Color.White.copy(.8f))
        }
    }
}
