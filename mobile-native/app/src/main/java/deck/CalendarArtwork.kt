package deck

import android.graphics.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.core.graphics.withSave
import java.time.ZonedDateTime
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.min

internal fun weekdayLines(day: String): List<String> = when (day) {
    "wednesday" -> listOf("wed", "nes", "day")
    "saturday" -> listOf("sat", "ur", "day")
    "thursday" -> listOf("thu", "rs", "day")
    "tuesday" -> listOf("tu", "es", "day")
    else -> listOf(day.dropLast(3), "day")
}

@Composable
internal fun CalendarArtwork(face: String, now: ZonedDateTime, time: String, weather: Weather?) {
    val res = LocalContext.current.resources
    val originalWeekday = face == "weekday" && now.dayOfWeek.value == 3
    val template = remember(face, res, originalWeekday) {
        val id = when (face) {
            "blocks" -> R.drawable.calendar_blocks
            "circuit" -> R.drawable.calendar_circuit
            "orbit" -> R.drawable.calendar_orbit
            "weekday" -> if (originalWeekday) R.drawable.calendar_weekday else 0
            else -> 0
        }
        if (id == 0) null else BitmapFactory.decodeResource(res, id)
    }
    val art = remember(face, template) { CalendarPainter(template) }
    Canvas(M.fillMaxSize()) {
        drawContext.canvas.nativeCanvas.withSave {
            val side = min(size.width, size.height)
            translate((size.width - side) / 2, (size.height - side) / 2)
            scale(side / 474f, side / 474f)
            art.draw(this, face, now, time, weather)
        }
    }
}

private class CalendarPainter(val template: Bitmap?) {
    private val ink = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val heavy = if (android.os.Build.VERSION.SDK_INT >= 28) Typeface.create(Typeface.DEFAULT, 900, false)
        else Typeface.create("sans-serif-black", Typeface.NORMAL)
    private val regular = Typeface.create("sans-serif", Typeface.NORMAL)
    private val narrow = Typeface.create("sans-serif-condensed", Typeface.NORMAL)
    private val blue = 0xff0085ff.toInt()
    private val brown = 0xff7f3434.toInt()
    private val pink = 0xffff3dc9.toInt()
    private val gray = 0xffd9d9d9.toInt()

    // Fit the actual glyph outlines to the reference's print areas.
    private fun Canvas.label(text: String, x: Int, y: Int, w: Int, h: Int, color: Int,
                             font: Typeface = heavy, spacing: Float = -.115f) {
        if (text.isEmpty()) return
        ink.typeface = font
        ink.textSize = 160f
        ink.color = color
        val path = Path()
        var left = 0f
        for (i in text.indices) {
            val glyph = Path()
            ink.getTextPath(text, i, i + 1, left, 0f, glyph)
            path.addPath(glyph)
            left += ink.measureText(text, i, i + 1) + spacing * ink.textSize
        }
        val bounds = RectF()
        path.computeBounds(bounds, true)
        val target = RectF(x.toFloat(), y.toFloat(), (x+w).toFloat(), (y+h).toFloat())
        path.transform(Matrix().apply { setRectToRect(bounds, target, Matrix.ScaleToFit.FILL) })
        if (font == heavy && color == blue) {
            ink.style = Paint.Style.FILL_AND_STROKE
            ink.strokeJoin = Paint.Join.ROUND
            ink.strokeWidth = h * .055f
        }
        drawPath(path, ink)
        ink.style = Paint.Style.FILL
    }

    private fun Canvas.clearBox(l: Int, t: Int, r: Int, b: Int, color: Int = gray) {
        ink.color = color
        drawRect(l.toFloat(), t.toFloat(), r.toFloat(), b.toFloat(), ink)
    }

    fun draw(c: Canvas, face: String, now: ZonedDateTime, time: String, weather: Weather?) = with(c) {
        val day = now.dayOfWeek.name.lowercase(Locale.US)
        val temp = weather?.degrees?.let { if (it >= 0) "+$it" else "$it" } ?: "—"
        val clip = Path().apply { addRoundRect(0f, 0f, 474f, 474f, 63f, 63f, Path.Direction.CW) }
        clipPath(clip)
        if (template != null) {
            // The lime channel is the dial mask. Discard the sample hands entirely.
            if (face == "orbit") {
                drawColor(0xfff73485.toInt())
                ink.colorFilter = ColorMatrixColorFilter(floatArrayOf(
                    0f,0f,0f,0f,197f, 0f,0f,0f,0f,218f, 0f,0f,0f,0f,37f, 0f,1.54f,0f,0f,-80f
                ))
            }
            drawBitmap(template, null, Rect(0,0,474,474), ink)
            ink.colorFilter = null
            if (face == "weekday") return@with
        }
        when (face) {
            "blocks" -> {
                val sky = 0xff9edcff.toInt()
                clearBox(27,49,170,196,sky)
                clearBox(304,49,455,196,sky)
                clearBox(25,290,264,411,sky)
                clearBox(296,266,452,418,sky)
                label(time.take(2),38,60,121,123,blue,heavy,-.15f)
                label(time.takeLast(2),313,59,130,125,blue,heavy,-.15f)
                label(day.take(3),31,302,223,98,blue,heavy,-.13f)
                label(weather?.degrees?.toString() ?: "—",303,284,138,124,blue,heavy,-.14f)
                ink.style = Paint.Style.STROKE
                ink.strokeWidth = 4f
                ink.color = blue
                drawCircle(440f,278f,7f,ink)
                ink.style = Paint.Style.FILL
            }
            "circuit" -> {
                clearBox(188,34,294,71)
                clearBox(185,101,290,217)
                clearBox(184,244,291,357)
                clearBox(64,294,135,321)
                clearBox(201,422,279,451)
                label(now.month.getDisplayName(TextStyle.SHORT, Locale.US).uppercase(Locale.US),193,40,90,26,brown,heavy,0f)
                label(time.take(2),194,109,92,102,brown,narrow,.01f)
                label(time.takeLast(2),191,248,96,102,brown,narrow,.01f)
                label(day.take(3).uppercase(Locale.US),70,295,49,21,pink,regular,0f)
                label(temp,201,423,75,25,brown,heavy,-.04f)
                for (i in 0..6) {
                    val x = if (i == 6) 94 else 62 + (i%3)*32
                    val y = 351 + (i/3)*32
                    ink.color = if (i == now.dayOfWeek.value-1) pink else brown
                    drawCircle(x.toFloat(),y.toFloat(),14f,ink)
                    label("MTWTFSS"[i].toString(),x-5,y-5,10,10,gray,regular)
                }
                withSave {
                    rotate(15f,395f,307f)
                    clearBox(361,284,429,331)
                    label("SUN↑",362,286,61,17,brown,heavy,0f)
                    label(weather?.sunrise ?: "—",370,307,47,16,brown,heavy,0f)
                }
                ink.color = gray
                drawCircle(399f,391f,25f,ink)
                val symbol = when (weather?.code) {
                    null -> "—"
                    0,1 -> "☀"
                    2,3,45,48 -> "☁"
                    in 71..77,85,86 -> "❄"
                    in 95..99 -> "ϟ"
                    else -> "☂"
                }
                ink.typeface = regular
                ink.color = pink
                ink.textSize = 33f
                drawText(symbol,399f - ink.measureText(symbol)/2,402f,ink)
            }
            "blue", "coral" -> {
                drawColor(0xffdbdbdb.toInt())
                if (face == "blue") {
                    pill(237f,87.5f,308,0f,time,false)
                    pill(237f,237f,237,0f,temp,false)
                    pill(237f,386.5f,449,0f,day,false)
                } else {
                    pill(235f,85f,449,1.7f,day,true)
                    pill(350f,248f,237,-9f,temp,true)
                    pill(162f,387f,308,4f,time,true)
                }
            }
            "orbit" -> {
                ink.color = 0xfff73485.toInt()
                drawCircle(237f,237f,49f,ink)
                hand((now.hour % 12 + now.minute/60f)*30f,94f)
                hand(now.minute*6f,194f)
                ink.color = Color.BLACK
                drawCircle(237f,237f,26f,ink)
            }
            "weekday" -> {
                drawColor(0xffe7e7e7.toInt())
                val lines = weekdayLines(day)
                val heights = if (lines.size == 3) listOf(147,144,165) else listOf(222,245)
                val tops = if (lines.size == 3) listOf(0,153,309) else listOf(0,229)
                lines.forEachIndexed { i, line ->
                    val width = min(445, line.length * 125)
                    label(line, if (i == 0) 13 else 20,tops[i],width,heights[i],Color.RED,regular,-.05f)
                }
            }
        }
    }

    private fun Canvas.hand(angle: Float, length: Float) = withSave {
        rotate(angle,237f,237f)
        translate(237f,237f)
        val arrow = Path().apply {
            moveTo(0f,-length); lineTo(-23f,40f-length); lineTo(23f,40f-length); close()
            addRect(-4f,39f-length,4f,0f,Path.Direction.CW)
        }
        ink.color = 0x88000000.toInt()
        withSave { translate(3f,4f); drawPath(arrow,ink) }
        ink.color = Color.BLACK
        drawPath(arrow,ink)
    }

    private fun Canvas.pill(cx: Float, cy: Float, width: Int, angle: Float, text: String, coral: Boolean) = withSave {
        translate(cx,cy)
        rotate(angle)
        val half = width/2f
        val rect = RectF(-half,-75f,half,75f)
        val fill = if (coral) 0xffff8888.toInt() else blue
        // Nested, offset capsules produce a soft inset shadow on the upper left.
        clipPath(Path().apply { addRoundRect(rect,75f,75f,Path.Direction.CW) })
        repeat(25) { i ->
            val t = i / 24f
            val scale = 1f - .55f * (1f-t) * (1f-t)
            ink.color = Color.rgb((Color.red(fill)*scale).toInt(),
                (Color.green(fill)*scale).toInt(), (Color.blue(fill)*scale).toInt())
            drawRoundRect(rect,75f,75f,ink)
            rect.offset(.68f, .83f)
        }
        val w = when(width) { 449 -> 376; 308 -> 221; else -> 156 }
        label(text,-w/2,if (width == 449) -51 else -52,w,if (width == 449 && text.any { it in "ygpq" }) 117 else 96,if (coral) 0xfffaff00.toInt() else 0xffffd703.toInt(),heavy,-.10f)
    }
}
