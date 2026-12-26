package deck

import android.os.SystemClock
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.*
import java.util.Locale
import kotlin.math.*
import kotlinx.coroutines.*
import okhttp3.Request
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

fun elapsed(ms: Long) = String.format(Locale.US, "%02d:%02d", ms / 60000, ms / 1000 % 60)

fun Reading.position(): Long {
    val advance =
        if (data.s("status") == "Playing")
            (SystemClock.elapsedRealtime() - at) * data.optDouble("rate", 1.0)
        else 0.0
    return (data.n("position") / 1000 + advance)
        .toLong()
        .coerceIn(0, max(1, data.optLong("length") / 1000))
}

// The grid, Music and Cover lyric style can show the same art. Retain one
// decoded bitmap weakly so Android can reclaim it as soon as memory is needed.
internal class CoverCache {
    private val lock = Mutex()
    private var key = ""
    private var image: java.lang.ref.WeakReference<ImageBitmap>? = null

    suspend fun load(url: String, decode: () -> ImageBitmap?): ImageBitmap? = lock.withLock {
        if (key == url) image?.get()?.let { return@withLock it }
        decode()?.also {
            key = url
            image = java.lang.ref.WeakReference(it)
        }
    }
}

@Composable
internal fun Cover(url: String, m: Modifier) {
    val thumbnail = url.startsWith("data:image/jpeg;base64,") && url.length <= 100_000
    if (!thumbnail && !url.startsWith("https://")) return
    val active = Active.current
    val covers = VM.current.covers
    var image by remember(url) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(url, active) {
        if (active && image == null) {
            image =
                withContext(Dispatchers.IO) {
                    covers.load(url) { runCatching {
                        val bytes =
                            if (thumbnail) {
                                android.util.Base64.decode(url.substringAfter(','), android.util.Base64.DEFAULT)
                            } else {
                                Bridge.client.newCall(Request.Builder().url(url).build()).execute().use {
                                    it.body!!.source().also { source -> require(!source.request(2097153)) }
                                        .readByteArray()
                                }
                            }
                        require(bytes.size <= 2097152)
                        val options =
                            android.graphics.BitmapFactory.Options().apply {
                                inJustDecodeBounds = true
                            }
                        android.graphics.BitmapFactory.decodeByteArray(
                            bytes,
                            0,
                            bytes.size,
                            options,
                        )
                        options.inJustDecodeBounds = false
                        while (
                            max(options.outWidth, options.outHeight) /
                                options.inSampleSize.coerceAtLeast(1) > 512
                        ) options.inSampleSize =
                            options.inSampleSize.coerceAtLeast(1) * 2
                        android.graphics.BitmapFactory.decodeByteArray(
                                bytes,
                                0,
                                bytes.size,
                                options,
                            )
                            ?.asImageBitmap()
                        }
                        .getOrNull() }
                }
        }
    }
    image?.let { Image(it, null, m, contentScale = ContentScale.Crop) }
}

@Composable
fun Music(full: Boolean, expand: (Boolean) -> Unit) {
    val vm = VM.current
    val b = Link.current
    var preview by remember { mutableStateOf<Long?>(null) }
    val reading = feed("/media", 1500, !vm.busy && preview == null)
    val d = reading.data
    val problem = reading.error.ifBlank { vm.feedback }
    val length = max(1, d.optLong("length") / 1000)
    val title =
        if (d.s("status") == "Stopped" && d.s("title") == "Unknown track") "Nothing playing"
        else
            d.s("title").ifBlank { if (d.length() > 0) "Start playback on your PC" else "PC media" }
    val playing = d.s("status") == "Playing"
    fun send(action: String, value: String = "") {
        val fields = mutableListOf("action" to action, "value" to value)
        if (action != "output-volume") {
            fields += "player" to d.s("player")
            fields += "track" to d.s("track")
        }
        vm.send(b, "/media", fields)
    }
    fun seek(ms: Long) {
        send("seek", (ms.coerceIn(0, length) * 1000).toString())
    }

    if (full) {
        Lyrics(reading, problem) { action ->
            val capability = when (action) {
                "Previous" -> "previous"
                "Next" -> "next"
                else -> "toggle"
            }
            if (!vm.busy && d.optBoolean(capability)) send(action)
        }
        return
    }
    val enabled = d.optBoolean("seek") && !vm.busy
    val surface = hardware
    Box(M.fillMaxSize().padding(20.dp, 16.dp, 20.dp, 34.dp), Alignment.Center) {
        Column(
            M.widthIn(max = 580.dp)
                .heightIn(max = 314.dp)
                .fillMaxSize()
                .frame(if (C.styled) Color.Transparent else C.panel, C.line)
                .padding(10.dp),
            Arrangement.spacedBy(8.dp),
        ) {
            Box(
                M.weight(1f)
                    .frame(C.panel, C.line)
                    .padding(3.dp)
                    .frame(if (C.styled) C.panel else Color.Black, surface.line, folded = true)
            ) {
                Texture()
                Column(M.fillMaxSize().padding(12.dp, 6.dp), Arrangement.SpaceBetween) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Txt(
                            d.s("source").ifBlank { "PC playback" }.uppercase(),
                            11,
                            surface.muted,
                            mono,
                            M.weight(1f),
                        )
                        if (d.s("status") != "") {
                            Spacer(
                                M.size(6.dp)
                                    .background(if (playing) surface.red else surface.edge)
                            )
                            Txt(d.s("status").uppercase(), 11, surface.muted, mono)
                        }
                        Row(
                            M.height(34.dp)
                                .frame(if (C.styled) C.panel else Color.Black, surface.line, folded = true)
                                .clickable { expand(true) }
                                .padding(horizontal = 9.dp),
                            Arrangement.spacedBy(6.dp),
                            Alignment.CenterVertically,
                        ) {
                            Icon("music", 15, surface.red)
                            Txt("LYRICS", 11, surface.red, mono)
                        }
                    }
                    Row(M.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                        Column(M.weight(1f)) {
                            Txt(title, 28, surface.text, pixel)
                            if (d.s("artist") != "") Txt(d.s("artist"), 14, surface.muted)
                            if (problem != "") Txt(problem, 12, surface.red)
                        }
                        Cover(d.s("art"), M.size(44.dp))
                    }
                    PlaybackProgress(reading, playing, length, preview, enabled, surface,
                        { preview = it }, ::seek)
                }
            }
            Box(M.fillMaxWidth().height(7.dp).padding(horizontal = 16.dp)) {
                Texture(R.drawable.grille, surface.edge)
            }
            Row(M.fillMaxWidth(), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
                listOf("Previous", if (playing) "Pause" else "Play", "Next")
                    .forEachIndexed { i, action ->
                        Key(
                            action,
                            listOf(
                                "skip-back",
                                if (playing) "pause" else "play",
                                "skip-forward",
                            )[i],
                            i == 1,
                            !vm.busy &&
                                d.optBoolean(listOf("previous", "toggle", "next")[i]),
                            M.weight(if (i == 1) 1.3f else 1f).height(48.dp),
                            true,
                        ) {
                            send(action)
                        }
                    }
                val pc = !d.isNull("outputVolume")
                val muted = pc && d.optBoolean("outputMuted")
                val volume =
                    if (muted) 0f else d.n(if (pc) "outputVolume" else "volume").toFloat()
                Row(
                    M.weight(2.2f)
                        .height(48.dp)
                        .frame(C.raised, C.edge)
                        .padding(horizontal = 12.dp),
                    Arrangement.spacedBy(12.dp),
                    Alignment.CenterVertically,
                ) {
                    Icon(if (muted) "volume-x" else "volume-2")
                    Slider(
                        if (pc) "PC output volume" else "Player volume",
                        volume,
                        !vm.busy && (pc || d.optBoolean("adjustVolume")),
                        M.weight(1f),
                        trackColor = surface.text,
                    ) {
                        send(if (pc) "output-volume" else "volume", it.toString())
                    }
                }
            }
        }
    }
}


// Only the slider and timestamps depend on the half-second playback tick.
@Composable
private fun PlaybackProgress(reading: Reading, playing: Boolean, length: Long, preview: Long?,
                             enabled: Boolean, surface: Palette, onPreview: (Long?) -> Unit,
                             seek: (Long) -> Unit) {
    val active = Active.current
    val pos by
        produceState(reading.position(), reading, active, playing) {
            value = reading.position()
            while (active && playing) {
                delay(500)
                value = reading.position()
            }
        }
    val time = preview ?: pos
    CompositionLocalProvider(Theme provides surface) {
        Slider(
            "Playback position",
            time.toFloat() / length,
            enabled,
            M.fillMaxWidth(),
            { f -> onPreview(f?.let { (it * length).toLong() }) },
            tape = true,
        ) {
            seek((it * length).toLong())
        }
    }
    Row(
        M.fillMaxWidth(),
        Arrangement.SpaceBetween,
        Alignment.CenterVertically,
    ) {
        Txt(elapsed(time), 30, surface.text, pixel)
        if (length > 1) Txt(elapsed(length), 11, surface.muted, mono)
    }
}
