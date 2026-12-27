package deck

import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import androidx.exifinterface.media.ExifInterface
import android.media.MediaMetadataRetriever
import android.os.Build
import androidx.compose.ui.unit.IntSize
import com.github.penfeizhou.animation.gif.GifDrawable
import com.github.penfeizhou.animation.gif.decode.GifParser
import com.github.penfeizhou.animation.webp.WebPDrawable
import com.github.penfeizhou.animation.webp.decode.WebPParser
import java.io.File

// The retriever only implements AutoCloseable from Android 10.
internal inline fun <T> withRetriever(block: (MediaMetadataRetriever) -> T): T {
    val retriever = MediaMetadataRetriever()
    return try { block(retriever) } finally { retriever.release() }
}

internal fun MediaMetadataRetriever.posterFrame(width: Int, height: Int): Bitmap? {
    val option = MediaMetadataRetriever.OPTION_CLOSEST_SYNC
    if (Build.VERSION.SDK_INT >= 27) return getScaledFrameAtTime(0, option, width, height)
    return getFrameAtTime(0, option)?.fitInside(width, height)
}

private fun Bitmap.fitInside(w: Int, h: Int): Bitmap {
    val scale = minOf(1f, w.toFloat() / width, h.toFloat() / height)
    if (scale == 1f) return this
    return Bitmap.createScaledBitmap(this, (width * scale).toInt().coerceAtLeast(1),
        (height * scale).toInt().coerceAtLeast(1), true).also { if (it !== this) recycle() }
}

internal fun legacyDrawable(resources: Resources, file: File, frame: IntSize, fit: Boolean,
                            zoom: Float, limit: Int, play: Boolean): Drawable {
    val animation = when {
        play && WebPParser.isAWebP(file.path) -> WebPDrawable.fromFile(file.path)
        play && GifParser.isGif(file.path) -> GifDrawable.fromFile(file.path)
        else -> null
    }
    if (animation != null) {
        animation.setAutoPlay(false)
        animation.setLoopLimit(0)
        val source = IntSize(animation.intrinsicWidth, animation.intrinsicHeight)
        require(source.width > 0 && source.height > 0)
        val target = decodeSize(source, frame, fit, zoom, limit)
        animation.frameSeqDecoder.setDesiredSize(target.width, target.height)
        return animation
    }
    return BitmapDrawable(resources, legacyBitmap(file, limit, frame, fit, zoom))
}

internal fun legacyBitmap(file: File, limit: Int, frame: IntSize = IntSize.Zero,
                          fit: Boolean = false, zoom: Float = 1f): Bitmap {
    if (WebPParser.isAWebP(file.path)) {
        val decoder = WebPDrawable.fromFile(file.path).frameSeqDecoder
        // setDesiredSize posts a decoder reset, which races synchronous frame reads.
        // Read the first frame before scaling it for a static preview.
        return requireNotNull(decoder.getFrameBitmap(0)).fitInside(limit, limit)
    }
    val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.path, options)
    val w = options.outWidth
    val h = options.outHeight
    require(w > 0 && h > 0)
    val orientation = if (options.outMimeType == "image/jpeg") runCatching {
        ExifInterface(file.path).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1)
    }.getOrDefault(1) else 1
    val source = if (orientation in 5..8) IntSize(h, w) else IntSize(w, h)
    val target = decodeSize(source, frame, fit, zoom, limit)
    options.inJustDecodeBounds = false
    options.inSampleSize = Integer.highestOneBit(minOf(source.width / target.width, source.height / target.height))
    val raw = requireNotNull(BitmapFactory.decodeFile(file.path, options))
    val matrix = Matrix().apply {
        when (orientation) {
            2 -> setScale(-1f, 1f)
            3 -> setRotate(180f)
            4 -> setScale(1f, -1f)
            5 -> { setRotate(90f); postScale(-1f, 1f) }
            6 -> setRotate(90f)
            7 -> { setRotate(-90f); postScale(-1f, 1f) }
            8 -> setRotate(-90f)
        }
    }
    val oriented = if (matrix.isIdentity) raw else
        Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true).also { if (it !== raw) raw.recycle() }
    return oriented.fitInside(target.width, target.height)
}
