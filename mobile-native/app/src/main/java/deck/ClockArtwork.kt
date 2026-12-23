package deck

import android.content.res.Resources
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Paint
import android.graphics.Paint.Align.*
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.core.graphics.withSave
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import kotlin.math.min

// Fit the ink, excluding font bearings and line spacing, to the widget only.
@Composable
internal fun TimeWidgetDigits(time: String, color: Color) {
    val resources = LocalContext.current.resources
    val fontId = R.font.kubeon
    val font = remember(resources, fontId) { resources.getFont(fontId) }
    androidx.compose.foundation.layout.Spacer(M.fillMaxSize().drawWithCache {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = font
            textSize = 1000f
            this.color = color.toArgb()
        }
        val digits = Path()
        paint.getTextPath(time, 0, time.length, 0f, 0f, digits)
        val bounds = RectF()
        digits.computeBounds(bounds, true)
        val transform = Matrix()
        transform.setRectToRect(bounds, RectF(0f, 0f, size.width, size.height), Matrix.ScaleToFit.FILL)
        digits.transform(transform)
        onDrawBehind { drawContext.canvas.nativeCanvas.drawPath(digits, paint) }
    })
}

// Artwork uses the view boxes and baseline coordinates of the React Native faces.
@Composable
internal fun ClockArtwork(name: String, now: ZonedDateTime, time: String, detail: String,
                          selected: Color?, full: Boolean = false) {
    val resources = LocalContext.current.resources
    val cut = C.cut
    val art = remember(resources, cut) { FacePainter(resources, cut) }
    val light = C == Light
    val text = C.text.toArgb()
    Canvas(M.fillMaxSize()) {
        drawContext.canvas.nativeCanvas.withSave {
            if (name == "Kubeon") {
                translate(0f, size.height * .158f)
                scale(size.width / 406f, size.height * .684f / 100f)
                art.label(this, time, 203, 94, 100, R.font.kubeon, selected?.toArgb() ?: text, CENTER, 402)
                return@withSave
            }
            val mapFull = name == "World map" && full
            val h = if (name == "Seconds Ring") 300 else 260
            val u = if (mapFull) min(size.width / 628, size.height / 244)
                    else min(size.width / 660, size.height / h)
            translate(size.width / 2, size.height / 2)
            scale(u, u)
            translate(-330f, -h / 2f)
            art.draw(this, name, now, time, detail, selected?.toArgb(), text, light)
        }
    }
}

private class FacePainter(private val resources: Resources, private val cut: Boolean) {
    private val fonts = mutableMapOf<Int, Typeface>()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    fun label(c: Canvas, value: String, x: Int, y: Int, size: Int, font: Int, ink: Int,
              align: Paint.Align = LEFT, limit: Int = 660, spacing: Float = 0f) {
        if (value.isEmpty()) return
        val p = paint.apply {
            color = ink
            typeface = fonts.getOrPut(font) { resources.getFont(font) }
            textSize = size.toFloat()
            textAlign = align
            letterSpacing = spacing / size
            textScaleX = 1f
            textScaleX = min(1f, limit / measureText(value))
        }
        c.drawText(value, x.toFloat(), y.toFloat(), p)
    }

    fun draw(c: Canvas, name: String, date: ZonedDateTime, time: String, detail: String,
             selected: Int?, text: Int, light: Boolean) {
        fun tone(day: Int, night: Int) = (if (light) day else night) or 0xff000000.toInt()
        fun formatted(pattern: String) = date.format(DateTimeFormatter.ofPattern(pattern))
        val mono = R.font.geistmono
        val accent = selected ?: if (cut) text else tone(0x805006, 0xffc35a)
        when (name) {
            "Seconds Ring" -> {
                label(c, formatted("EEE d").uppercase(), 330, 59, 20, mono, text, CENTER, 350, 2f)
                label(c, time, 330, 204, 165, R.font.superblocky, accent, CENTER, 590)
                label(c, detail, 330, 239, 14, mono, text, CENTER, 160, 2f)
            }
            "World map" -> {
                label(c, "UTC" + date.offset.id.replace("Z", "+00:00"), 27, 163, 13, mono, accent)
                label(c, time, 27, 221, 33, R.font.akony, selected ?: text, LEFT, 240)
                label(c, detail, 27, 246, 13, mono, text, LEFT, 220, 1.4f)
            }
        }
    }
}
