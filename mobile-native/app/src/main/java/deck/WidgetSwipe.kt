package deck

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import kotlin.math.abs

internal val musicFaces = listOf("case", "spin", "cover", "vinyl") + cassettes.keys
internal val calendarFaces = listOf("classic", "blocks", "circuit", "blue", "orbit", "coral", "weekday")

internal fun nextFace(faces: List<String>, current: String, step: Int) =
    faces[Math.floorMod(faces.indexOf(current).coerceAtLeast(0) + step, faces.size)]

// Consume only vertical drags. Horizontal drags belong to the album or page pager.
@Composable
internal fun faceSwipe(change: (Int) -> Unit): Modifier {
    val update by rememberUpdatedState(change)
    return M.pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown(false, PointerEventPass.Initial)
            val threshold = (size.height * .20f).coerceIn(18.dp.toPx(), 52.dp.toPx())
            var vertical = false
            while (true) {
                val p = awaitPointerEvent(PointerEventPass.Initial).changes.singleOrNull() ?: break
                if (p.id != down.id || p.isConsumed) break
                val delta = p.position - down.position
                if (!vertical) {
                    if (!p.pressed) break
                    if (delta.getDistance() < viewConfiguration.touchSlop) continue
                    if (abs(delta.x) >= abs(delta.y)) break
                    vertical = true
                }
                p.consume()
                if (!p.pressed) {
                    if (abs(delta.y) >= threshold) update(if (delta.y < 0) 1 else -1)
                    break
                }
            }
        }
    }.semantics {
        customActions = listOf(
            CustomAccessibilityAction("Next face") { update(1); true },
            CustomAccessibilityAction("Previous face") { update(-1); true }
        )
    }
}
