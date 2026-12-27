package deck

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.unit.dp
import org.json.JSONObject

internal val LocalShortcutIcons = compositionLocalOf<JSONObject?> { null }
@Composable
internal fun cachedShortcutIcon(name: String): String {
    val last = VM.current.shortcutAppearance[name] ?: LocalShortcutIcons.current?.s(name)
    return last.orEmpty().ifBlank { shortcuts[name] ?: "grid" }
}

internal val LocalSymbols = compositionLocalOf<Map<String, String>> { emptyMap() }

@Composable
internal fun rememberSymbols(): Map<String, String> {
    val assets = LocalContext.current.assets
    val paths by produceState(emptyMap<String, String>(), assets) {
        value = withContext(Dispatchers.IO) {
            val data = JSONObject(assets.open("navigation.json").bufferedReader().use { it.readText() })
            data.keys().asSequence().associateWith { data.getString(it) }
        }
    }
    return paths
}

@Composable
internal fun SymbolIcon(path: String, pixels: Int, ink: Color, logo: Boolean) {
    val custom = remember(path, logo) {
        PathParser().parsePathString(path).toPath().apply {
            if (!logo) fillType = PathFillType.EvenOdd
        }
    }
    Canvas(M.size(pixels.dp)) {
        scale(size.width / 24f, size.height / 24f, Offset.Zero) { drawPath(custom, ink) }
    }
}
