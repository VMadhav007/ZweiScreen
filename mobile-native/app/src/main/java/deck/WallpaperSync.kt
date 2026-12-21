package deck

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.media.MediaMetadataRetriever
import android.util.Base64
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// PC imports already carry their content hash. Never put local filenames on the wire.
internal fun wallpaperKey(id: String): String {
    if (id.isEmpty()) return "plain"
    val prefix = id.substringBefore('_')
    if (prefix.matches(Regex("[iv][a-f0-9]{64}"))) return prefix.drop(1)
    return MessageDigest.getInstance("SHA-256").digest(id.toByteArray())
        .joinToString("") { "%02x".format(it) }
}

private fun poster(file: File): String {
    val image = if (file.name.startsWith("v")) {
        MediaMetadataRetriever().use { video ->
            video.setDataSource(file.path)
            requireNotNull(video.getScaledFrameAtTime(0, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, 800, 800))
        }
    } else {
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(file)) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val width = info.size.width
            val height = info.size.height
            val side = maxOf(width, height)
            if (side > 800) decoder.setTargetSize(maxOf(1, width * 800 / side), maxOf(1, height * 800 / side))
        }
    }
    try {
        val bytes = ByteArrayOutputStream()
        check(image.compress(Bitmap.CompressFormat.JPEG, 72, bytes))
        return Base64.encodeToString(bytes.toByteArray(), Base64.NO_WRAP)
    } finally {
        image.recycle()
    }
}

internal suspend fun Context.publishWallpaper(bridge: Bridge, id: String) {
    val key = wallpaperKey(id)
    val state = bridge.get("/wallpaper/$key")
    if (state.optBoolean("current")) return
    val fields = mutableListOf("token" to state.getString("token"), "id" to key)
    if (state.getBoolean("needsStill") && id.isNotEmpty()) {
        require(File(id).name == id)
        fields += "still" to withContext(Dispatchers.IO) { poster(File(filesDir, "art/$id")) }
    }
    bridge.get("/wallpaper", fields)
}
