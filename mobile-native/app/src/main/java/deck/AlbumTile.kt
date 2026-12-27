package deck

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import kotlin.math.abs

internal fun musicSwipe(dx: Float, threshold: Float): String? = when {
    dx >= threshold -> "Previous"
    dx <= -threshold -> "Next"
    else -> null
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun AlbumTile(reading: Reading, face: String, accent: Color, label: String, launch: Boolean,
                       busy: Boolean, command: (String) -> Unit) {
    val data = reading.data
    val playing = data.s("status") == "Playing"
    val title = data.s("title").ifBlank { label.ifBlank { "Music" } }
    val toggle = if (playing) "Pause" else "Play"
    val haptic = LocalHapticFeedback.current
    val send by rememberUpdatedState(command)
    var travel by remember { mutableFloatStateOf(0f) }
    val cassette = cassettes[face]
    val art = data.s("art")
    val previous = data.optBoolean("previous")
    val next = data.optBoolean("next")
    // Claim horizontal gestures inside the cover before the outer page pager.
    val gesture = M.pointerInput(data.s("track"), busy, previous, next, haptic) {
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
                    travel = (delta.x / size.width).coerceIn(-.5f, .5f)
                    if (!p.pressed) {
                        val action = musicSwipe(delta.x, threshold)
                        if (action != null && (if (action == "Next") next else previous)) {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            send(action)
                        }
                        break
                    }
                }
                travel = 0f
            }
        } finally { travel = 0f }
    }
    val canToggle = data.optBoolean("toggle")
    BoxWithConstraints(M.fillMaxSize().then(gesture)
        .combinedClickable(
            enabled = !busy && (canToggle || launch),
            onClickLabel = toggle,
            onClick = { if (canToggle) send(toggle) },
            onLongClickLabel = if (launch) "Open Music" else null,
            onLongClick = if (launch) ({ send("Open Music") }) else null,
        ).semantics {
            contentDescription = listOf(title, data.s("artist")).filter { it.isNotBlank() }.joinToString(", ")
            customActions = buildList {
                if (next && !busy) add(CustomAccessibilityAction("Next track") { send("Next"); true })
                if (previous && !busy) add(CustomAccessibilityAction("Previous track") { send("Previous"); true })
            }
        }.background(if (cassette == null) Color(0xff303036) else Color.Transparent)) {
        val offset by animateFloatAsState(travel, if (travel == 0f) tween(180) else snap(),
            label = "Album slide")
        if (offset != 0f) {
            val back = offset > 0
            val available = if (back) previous else next
            val arrowSize = (minOf(maxWidth, maxHeight) * .14f).coerceIn(14.dp, 32.dp)
            Box(M.align(if (back) Alignment.CenterStart else Alignment.CenterEnd)
                .fillMaxWidth(.5f).fillMaxHeight(), Alignment.Center) {
                Canvas(M.size(arrowSize).graphicsLayer { scaleX = if (back) -1f else 1f }) {
                    val w = size.width
                    val arrows = Path()
                    for (x in listOf(0f, w * .5f)) {
                        arrows.moveTo(x, w * .18f)
                        arrows.lineTo(x + w * .48f, w * .5f)
                        arrows.lineTo(x, w * .82f)
                        arrows.close()
                    }
                    drawPath(arrows, if (available) Color.White else Dark.muted)
                }
            }
        }
        Box(M.fillMaxSize().graphicsLayer { translationX = offset * size.width }
            .background(if (cassette == null) Color.Black else Color.Transparent), Alignment.Center) {
            if (cassette != null) CassetteFace(cassette, art, accent)
            else when (face) {
                "case", "spin" -> JewelCase(art, accent, offset, face == "spin" && playing)
                "vinyl" -> Vinyl(reading, title, accent, offset)
                else -> AlbumArt(art, accent)
            }
        }
    }
}
