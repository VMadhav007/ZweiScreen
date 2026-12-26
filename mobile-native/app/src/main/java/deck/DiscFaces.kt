package deck

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import kotlinx.coroutines.delay

@Composable
internal fun AlbumArt(art: String, accent: Color) {
    Texture()
    Icon("music", 32, accent)
    key(art) { Cover(art, M.fillMaxSize()) }
}

// Recover the moulded plastic and glare from the green disc in the tray photo.
// Green is around 180 on the flat print surface. Brighter and darker pixels
// carry the highlights and shadows, and blue picks up the white latch.
private fun caseLight(highlight: Boolean): ColorFilter {
    val tone = if (highlight) 255f else 0f
    val gain = if (highlight) 3.1f else -1.65f
    val level = if (highlight) 184f else 171f
    return ColorFilter.colorMatrix(ColorMatrix(floatArrayOf(
        0f, 0f, 0f, 0f, tone,
        0f, 0f, 0f, 0f, tone,
        0f, 0f, 0f, 0f, tone,
        0f, gain, if (highlight) .8f else 0f, 0f, -level * gain
    )))
}

@Composable
internal fun JewelCase(art: String, accent: Color, travel: Float, spinning: Boolean) {
    val angle = remember { mutableFloatStateOf(0f) }
    val active = Active.current
    LaunchedEffect(active, spinning) {
        if (active && spinning) {
            var last = withFrameNanos { it }
            while (true) {
                val now = withFrameNanos { it }
                angle.floatValue = (angle.floatValue + (now - last) * 3e-8f) % 360f
                last = now
            }
        }
    }
    val tray = painterResource(R.drawable.jewel_case)
    val neutral = remember { ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) }) }
    val light = remember { caseLight(true) }
    val shade = remember { caseLight(false) }
    BoxWithConstraints(M.aspectRatio(1f).clipToBounds(), Alignment.Center) {
        val photo = M.requiredSize(maxWidth)
        // All layers share the original photograph's 736px coordinate system.
        // Keep the case, latch and spindle fixed while the printed disc turns.
        Box(M.fillMaxSize().graphicsLayer { scaleX = 1.027f; scaleY = 1.027f }, Alignment.Center) {
            Image(tray, null, M.fillMaxSize(), colorFilter = neutral)
            Box(M.fillMaxSize(634f / 736f).clip(CircleShape)
                .background(Color.Black).graphicsLayer { rotationZ = angle.floatValue + travel * 95f }, Alignment.Center) {
                AlbumArt(art, accent)
            }
            Box(M.fillMaxSize(634f / 736f).clip(CircleShape), Alignment.Center) {
                for (filter in listOf(shade, light)) {
                    Image(tray, null, photo, colorFilter = filter)
                }
                Canvas(M.fillMaxSize()) {
                    val r = size.minDimension / 2
                    val clear = Color.Transparent
                    val shine = Color.White.copy(.34f)
                    drawCircle(Brush.sweepGradient(0f to shine, .035f to clear,
                        .38f to clear, .435f to Color.White.copy(.16f), .46f to clear,
                        .935f to clear, .982f to Color.White.copy(.10f), 1f to shine))
                    drawCircle(Color.Black.copy(.30f), r * .975f, style = Stroke(r * .045f))
                    drawCircle(Color.White.copy(.68f), r * .985f, style = Stroke(r * .006f))
                    drawCircle(Color.White.copy(.35f), r * .953f, style = Stroke(r * .006f))
                }
            }
            Box(M.fillMaxSize(184f / 736f).clip(CircleShape), Alignment.Center) {
                Image(tray, null, photo, colorFilter = neutral)
            }
        }
    }
}

@Composable
private fun Disc(art: String, accent: Color, travel: Float, modifier: Modifier) {
    Box(modifier.clip(CircleShape).background(Color(0xff242428)), Alignment.Center) {
        Box(M.fillMaxSize().graphicsLayer { rotationZ = travel * 95f }, Alignment.Center) {
            AlbumArt(art, accent)
        }
        Canvas(M.fillMaxSize()) {
            val r = size.minDimension / 2
            val white = Color.White
            val black = Color.Black
            drawCircle(Brush.sweepGradient(listOf(Color.Transparent, white.copy(.18f),
                Color.Transparent, black.copy(.12f), Color.Transparent, white.copy(.14f), Color.Transparent)))
            for (i in 0..5) {
                drawCircle(white.copy(.22f), r * (.30f + i * .018f), style = Stroke(r * .004f))
                drawCircle(white.copy(.16f), r * (.94f + i * .011f), style = Stroke(r * .003f))
            }
            drawCircle(white.copy(.62f), r * .995f, style = Stroke(r * .008f))
            drawCircle(Color(0xffa4a5b2), r * .287f)
            drawCircle(white.copy(.65f), r * .28f, style = Stroke(r * .006f))
            drawCircle(white.copy(.4f), r * .17f, style = Stroke(r * .024f))
            drawCircle(Color(0xffdedbd7), r * .14f)
            drawCircle(white.copy(.85f), r * .14f, style = Stroke(r * .005f))
        }
    }
}

@Composable
internal fun Vinyl(reading: Reading, title: String, accent: Color, travel: Float) {
    val data = reading.data
    val playing = data.s("status") == "Playing"
    val active = Active.current
    val length = data.optLong("length") / 1000
    val pos by produceState(reading.position(), reading, active) {
        value = reading.position()
        while (active && playing) {
            delay(500)
            value = reading.position()
        }
    }
    BoxWithConstraints(M.fillMaxSize().clipToBounds().background(
        Brush.verticalGradient(listOf(Color(0xffc4bfbb), Color(0xfff4f2ef))))) {
        val wide = maxWidth > maxHeight * 1.45f
        val side = if (wide) maxHeight else minOf(maxWidth, maxHeight)
        val ink = Color(0xff24211f)
        val font = with(androidx.compose.ui.platform.LocalDensity.current) { (side * .059f).toSp() }
        val disc = if (wide) M.align(Alignment.CenterStart).offset(x = -side * .48f)
                   else M.align(Alignment.TopCenter).offset(y = -side * .48f)
        Disc(data.s("art"), accent, travel, disc.requiredSize(side).shadow(side * .05f, CircleShape))
        val info = if (wide) M.padding(start = side * .53f, end = side * .18f)
                   else M.padding(top = side * .52f, bottom = side * .05f)
        val line = M.widthIn(max = if (wide) maxWidth * .7f else maxWidth * .76f)
        Column(info.fillMaxSize(), Arrangement.Center, Alignment.CenterHorizontally) {
            Canvas(M.size(side * .06f)) {
                val w = size.width
                for ((i, v) in listOf(.28f,.64f,.96f,.49f,.76f,.32f).withIndex()) {
                    val x = (i + .5f) * w / 6
                    val dy = w * (if (playing) v else .2f) / 2
                    drawLine(ink.copy(.45f), Offset(x,w/2-dy), Offset(x,w/2+dy), w*.075f, StrokeCap.Round)
                }
            }
            val style = TextStyle(color = ink, fontFamily = FontFamily.Monospace, fontSize = font)
            BasicText(data.s("artist"), line, style.copy(color = ink.copy(.55f)), maxLines = 1, overflow = TextOverflow.Ellipsis)
            BasicText(title, line, style, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Canvas(M.padding(vertical = side * .022f).size(side * .12f, side * .006f)) {
                drawRect(ink.copy(.14f))
                if (length > 0) drawRect(ink.copy(.6f), size = size.copy(width = size.width * (pos.toFloat()/length).coerceIn(0f,1f)))
            }
            val total = if (length > 0) elapsed(length) else "--:--"
            BasicText("${elapsed(pos)} / $total", style = style.copy(fontSize = font * .85f), maxLines = 1)
        }
    }
}
