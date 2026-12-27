package deck

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.*
import androidx.compose.ui.layout.ContentScale

internal val cassettes = mapOf(
    "cassette_4" to R.drawable.cassette_4,
    "cassette_5" to R.drawable.cassette_5,
    "cassette_6" to R.drawable.cassette_6,
    "cassette_7" to R.drawable.cassette_7,
)

@Composable
internal fun CassetteFace(tape: Int, art: String, accent: Color) {
    BoxWithConstraints(M.fillMaxSize(), Alignment.Center) {
        val ratio = (maxWidth / maxHeight).coerceIn(1.42f, 1.95f)
        val width = minOf(maxWidth, maxHeight * ratio)
        val height = width / ratio
        val shell = widgetImage(tape, width, height)
        Box(M.size(width, height)) {
            Box(M.offset(width * .055f, height * .045f).size(width * .89f, height * .72f),
                Alignment.Center) { AlbumArt(art, accent) }
            shell?.let { Image(it, null, M.fillMaxSize(), contentScale = ContentScale.FillBounds,
                filterQuality = FilterQuality.High) }
        }
    }
}
