@file:OptIn(
    androidx.compose.foundation.ExperimentalFoundationApi::class,
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class,
)

package deck

import android.os.Build
import android.graphics.ImageDecoder
import android.graphics.drawable.AnimatedImageDrawable
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.view.TextureView
import android.widget.ImageView
import androidx.activity.compose.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.pager.*
import androidx.compose.foundation.text.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.input.pointer.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.res.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.unit.*
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.exoplayer.*
import java.io.File
import java.util.UUID
import kotlin.math.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.drop

internal fun files(p: Map<String, String>, kind: String) =
    p["${kind}Items"].orEmpty().split('|').filter { it.isNotEmpty() }

private fun artDir(ctx: android.content.Context) = File(ctx.filesDir, "art")

internal fun validateArt(file: File, video: Boolean) {
    if (video) {
        withRetriever {
            it.setDataSource(file.path)
            require(it.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_VIDEO) == "yes")
        }
    } else if (Build.VERSION.SDK_INT < 28) {
        legacyBitmap(file, 16).recycle()
    } else {
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(file)) { decoder, _, _ ->
            decoder.setTargetSize(16, 16)
        }.recycle()
    }
}

private fun name(id: String) = id.substringAfter('_')

private fun video(id: String) = id.startsWith("v")

@Composable
fun Wallpaper(active: Boolean, hidden: Boolean) {
    val id = Pref.current["background"].orEmpty()
    if (hidden) return
    if (id != "") {
        // One shared wallpaper, with no palette tint or theme art over it.
        Spacer(M.fillMaxSize().background(Color.Black))
        Artwork(id, active && Motion.current, wallpaper = true)
        val brightness = (Pref.current["wallpaperBrightness"]?.toIntOrNull() ?: 42).coerceIn(0, 100)
        Spacer(M.fillMaxSize().background(Color.Black.copy(1f - brightness / 100f)))
        return
    }
    PlainWallpaper()
}

@Composable
private fun PlainWallpaper() {
    if (C.style == AppTheme.Block) {
        Image(painterResource(R.drawable.block_hazeglow), null,
            M.fillMaxSize(),
            contentScale = androidx.compose.ui.layout.ContentScale.Crop)
        return
    }
    if (C.style == AppTheme.Aura) {
        Spacer(M.fillMaxSize().drawWithCache {
            // Keep the luminous core in frame in both orientations.
            val w = size.width
            val h = size.height
            val center = Offset(.72f * w, .46f * h)
            val radius = size.minDimension * .44f
            val field = Brush.radialGradient(
                0f to Color(0xff09090b), .52f to Color(0xff101012),
                .64f to Color(0xff20175f), .73f to Color(0xff493abb),
                .85f to Color(0xffafa9ec), 1f to Color(0xfffafafe),
                center = Offset(w * .76f, h * .18f), radius = h * .8f)
            val rim = Brush.radialGradient(
                0f to Color.White, .54f to Color.White, .67f to Color(0xffcbd6ff),
                .76f to Color(0xff455edc), .84f to Color(0x994426cd),
                1f to Color(0x004426cd), center = center, radius = radius)
            val gold = Brush.radialGradient(
                0f to Color.White, .42f to Color(0xfffffeda), .59f to Color(0xfffff538),
                .68f to Color(0xffffbe29), .77f to Color(0x945c2b13),
                .91f to Color(0x005c2b13),
                center = center + Offset(0f, radius * .15f), radius = radius)
            val core = Brush.radialGradient(
                0f to Color.White, .51f to Color.White, .62f to Color(0xeafffef6),
                .76f to Color(0x00fff9dd), center = center - Offset(0f, radius * .09f),
                radius = radius)
            onDrawBehind {
                scale(w / h * 1.9f, 1f, Offset(w * .76f, h * .18f)) {
                    drawRect(field, topLeft = Offset(-h, 0f), size = Size(w + 2*h, h))
                }
                drawRect(rim)
                drawRect(gold)
                drawRect(core)
            }
        })
        return
    }
    if (C.cut) {
        Spacer(M.fillMaxSize().drawWithCache {
            val dots = Path()
            val step = 8.dp.toPx()
            val radius = 1.45.dp.toPx()
            var y = 0f
            while (y < size.height) {
                var x = 0f
                while (x < size.width) {
                    dots.addOval(Rect(Offset(x, y), radius))
                    x += step
                }
                y += step
            }
            val fade = Brush.linearGradient(listOf(Color.Black.copy(.14f), Color.Transparent,
                Color.Black.copy(.12f), Color.Transparent))
            onDrawBehind {
                drawPath(dots, fade)
            }
        })
        return
    }
    val tint by animateFloatAsState(if (C == Light) .85f else 0f, tween(110), label = "Tint")
    Spacer(M.fillMaxSize().background(Light.bg.copy(tint)))
}

@Composable
fun Library(kind: String, selection: String = kind, close: () -> Unit) {
    val ctx = LocalContext.current
    val vm = VM.current
    val p = Pref.current
    val list = files(p, kind)
    val selected = p[selection].orEmpty()
    val bg = kind == "background"
    var remove by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val picker =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
            if (uris.isNotEmpty())
                scope.launch {
                    busy = true
                    val added =
                        withContext(Dispatchers.IO) {
                            val dir = artDir(ctx).also { it.mkdirs() }
                            uris.mapNotNull { uri ->
                                val resolver = ctx.contentResolver
                                var dest: File? = null
                                runCatching {
                                        val video =
                                            resolver.getType(uri)?.startsWith("video/") == true
                                        val title =
                                            resolver
                                                .query(
                                                    uri,
                                                    arrayOf("_display_name"),
                                                    null,
                                                    null,
                                                    null,
                                                )
                                                ?.use {
                                                    if (it.moveToFirst()) it.getString(0) else null
                                                }
                                        val file =
                                            File(
                                                dir,
                                                (if (video) "v" else "i") +
                                                    UUID.randomUUID() +
                                                    "_" +
                                                    (title ?: "Media")
                                                        .replace(Regex("[/|]"), "-")
                                                        .takeLast(90),
                                            )
                                        dest = file
                                        resolver.openInputStream(uri)!!.use { input ->
                                            file.outputStream().use { input.copyTo(it) }
                                        }
                                        validateArt(file, video)
                                        file.name
                                    }
                                    .onFailure { dest?.delete() }
                                    .getOrNull()
                            }
                        }
                    if (added.isNotEmpty())
                        vm.save(
                            "${kind}Items" to (list + added).joinToString("|"),
                            selection to added.first(),
                        )
                    if (added.size != uris.size)
                        error = "Some files could not be imported. Choose a supported image or MP4."
                    busy = false
                }
        }
    @Composable
    fun ConfirmRemoval() {
        Txt("Delete the ZweiScreen copy of " + name(remove) + "?", 14, C.danger, lines = 2)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Key("Delete") {
                val id = remove
                val next = list - id
                vm.save(
                    "${kind}Items" to next.joinToString("|"),
                    kind to
                        if (id != selected) selected
                        else if (bg) "" else next.firstOrNull().orEmpty(),
                )
                val other = if (bg) "media" else "background"
                if (id !in files(p, other))
                    scope.launch(Dispatchers.IO) { File(artDir(ctx), id).delete() }
                remove = ""
            }
            Key("Cancel") { remove = "" }
        }
    }
    // Keep the confirmation in the immersive activity, without a second dimmed window.
    if (!bg && remove.isNotEmpty()) {
        Sheet("Delete media?", { remove = "" }) { ConfirmRemoval() }
        return
    }
    Sheet(if (bg) "Background" else if (selection != kind) "Choose widget media" else "Media library", { if (!busy) close() }) {
        Row(M.fillMaxWidth(), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
            Key(if (busy) "Working…" else if (bg) "Add art" else "Add media",
                "folder", enabled = !busy) {
                picker.launch(arrayOf("image/jpeg", "image/png", "image/gif", "image/webp", "video/mp4"))
            }
            if (bg) {
                val level = (p["wallpaperBrightness"]?.toIntOrNull() ?: 42).coerceIn(0, 100)
                var drag by remember { mutableStateOf<Float?>(null) }
                Column(M.weight(1f)) {
                    Txt("Brightness  ${drag?.let { (it * 100).roundToInt() } ?: level}%", 13)
                    Slider("Wallpaper brightness", level / 100f, !busy, M.fillMaxWidth(),
                        preview = { drag = it }) {
                        vm.save("wallpaperBrightness" to (it * 100).roundToInt().coerceIn(0, 100))
                    }
                }
            }
        }
        if (error != "") Txt(error, 13, C.danger, lines = 3)
        if (list.isEmpty() && !bg) Txt("Add a GIF, video, or image.")
        val choices = if (bg) listOf("") + list else list
        if (choices.isNotEmpty()) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = M.fillMaxWidth().heightIn(max = 210.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(choices, key = { it }) { id ->
                    Row(
                        M.fillMaxWidth()
                            .frame(if (C.modern && id == selected) C.panel else C.raised, if (id == selected) C.red else C.line)
                            .padding(6.dp),
                        Arrangement.spacedBy(6.dp),
                        Alignment.CenterVertically,
                    ) {
                        Row(
                            M.weight(1f).clickable(enabled = !busy) {
                                vm.save(selection to id)
                                close()
                            },
                            Arrangement.spacedBy(8.dp),
                            Alignment.CenterVertically,
                        ) {
                            Box(M.size(66.dp, 50.dp).background(if (id.isEmpty()) C.bg else Color.Black)) {
                                if (id.isNotEmpty()) Artwork(id, false, true) else PlainWallpaper()
                            }
                            Txt(name(id).ifBlank { "Plain" }, 13, if (id == selected) C.red else C.text,
                                m = M.weight(1f), lines = 2)
                        }
                        if (selection == kind && id.isNotEmpty()) Key("Remove", "x", enabled = !busy, only = true) { remove = id }
                    }
                }
            }
        }
    }
    if (bg && remove.isNotEmpty()) {
        androidx.compose.ui.window.Dialog(onDismissRequest = { remove = "" }) {
            Column(M.frame(C.panel, C.edge).padding(16.dp), Arrangement.spacedBy(12.dp)) {
                ConfirmRemoval()
            }
        }
    }
}

// Avoid a burst of native image and poster decoders when the page appears.
@OptIn(ExperimentalCoroutinesApi::class)
private val artworkDecoder = Dispatchers.IO.limitedParallelism(2)

@Composable
internal fun Artwork(id: String, play: Boolean, thumb: Boolean = false, wallpaper: Boolean = false, fit: Boolean = false, muted: Boolean = false,
                    crop: MediaCrop? = null, frame: IntSize = IntSize.Zero, onAspect: ((Float) -> Unit)? = null) {
    val ctx = LocalContext.current
    val file = remember(id) { File(artDir(ctx), id) }
    val movie = video(id)
    val zoom = if (frame == IntSize.Zero) 1f else crop?.zoom ?: 1f
    var posterReady by remember(id) { mutableStateOf(false) }
    var covered by remember(id, play, fit) { mutableStateOf(false) }
    val drawable by
        produceState<android.graphics.drawable.Drawable?>(null, id, thumb, frame, zoom, fit, Build.VERSION.SDK_INT < 28 && play) {
            // Keep the current frame visible while a larger shared crop decodes.
            if (!muted) value = null
            value =
                withContext(artworkDecoder) {
                    runCatching {
                            val limit =
                                if (thumb) 210
                                else ctx.resources.displayMetrics.widthPixels.coerceAtLeast(720)
                            if (movie)
                                withRetriever { r ->
                                    r.setDataSource(file.path)
                                    val w =
                                        r.extractMetadata(
                                                MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH
                                            )
                                            ?.toIntOrNull() ?: 16
                                    val h =
                                        r.extractMetadata(
                                                MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT
                                            )
                                            ?.toIntOrNull() ?: 9
                                    val target = decodeSize(IntSize(w.coerceAtLeast(1), h.coerceAtLeast(1)),
                                        frame, fit, zoom, limit)
                                    val bitmap =
                                        r.posterFrame(target.width, target.height)
                                    android.graphics.drawable.BitmapDrawable(ctx.resources, bitmap)
                                }
                            else if (Build.VERSION.SDK_INT < 28)
                                legacyDrawable(ctx.resources, file, frame, fit, zoom, limit, play)
                            else
                                ImageDecoder.decodeDrawable(ImageDecoder.createSource(file)) {
                                    decoder,
                                    info,
                                    _ ->
                                    val source = IntSize(info.size.width, info.size.height)
                                    val target = decodeSize(source, frame, fit, zoom, limit)
                                    if (target != source) decoder.setTargetSize(target.width, target.height)
                                }
                        }
                        .getOrNull()
                }
            // Finish extracting the poster before acquiring the playback decoder.
            // A failed poster must not prevent the actual video from playing.
            posterReady = true
        }
    val aspect = drawable?.let { it.intrinsicWidth.toFloat() / it.intrinsicHeight } ?: 0f
    LaunchedEffect(aspect) { if (aspect > 0 && aspect.isFinite()) onAspect?.invoke(aspect) }
    Box(M.fillMaxSize().clipToBounds().cropFrame(crop, aspect)) {
        val image = drawable
        // Keep the poster through the fade, then skip it behind opaque widget video.
        if (image != null && !covered) {
            AndroidView(
                { ImageView(it) },
                M.fillMaxSize(),
            ) {
                it.scaleType = if (fit) ImageView.ScaleType.FIT_CENTER else ImageView.ScaleType.CENTER_CROP
                if (it.drawable !== image) it.setImageDrawable(image)
            }
            DisposableEffect(image, play) {
                val animation = image as? android.graphics.drawable.Animatable
                if (play) {
                    if (Build.VERSION.SDK_INT >= 28 && image is AnimatedImageDrawable)
                        image.repeatCount = AnimatedImageDrawable.REPEAT_INFINITE
                    animation?.start()
                }
                onDispose { animation?.stop() }
            }
        }
        if (movie && play && (!muted || posterReady)) key(id, fit, muted) {
            Video(file, wallpaper || muted, fit, widget = muted, onAspect = onAspect,
                onCovered = { covered = it })
        }
    }
}

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@Composable
private fun Video(file: File, muted: Boolean, fit: Boolean, widget: Boolean, onAspect: ((Float) -> Unit)?,
                  onCovered: (Boolean) -> Unit) {
    val positions = VM.current.positions
    val ctx = LocalContext.current
    val texture = remember { TextureView(ctx).apply { alpha = 0f } }
    var failed by remember { mutableStateOf(false) }
    var videoAspect by remember { mutableFloatStateOf(0f) }
    fun updateTransform() {
        val w = texture.width
        val h = texture.height
        if (w <= 0 || h <= 0 || videoAspect <= 0f) return
        val ratio = videoAspect * h / w
        texture.setTransform(android.graphics.Matrix().apply {
            setScale(if (fit) min(1f, ratio) else max(1f, ratio),
                if (fit) min(1f, 1 / ratio) else max(1f, 1 / ratio), w / 2f, h / 2f)
        })
    }
    val player = remember {
        val buffer =
            DefaultLoadControl.Builder()
                .setBufferDurationsMs(500, if (widget) 1000 else 2000, 250, 500)
                .setTargetBufferBytes((if (widget) 2 else 8) * 1024 * 1024)
                .build()
        ExoPlayer.Builder(ctx).setLoadControl(buffer).build().apply {
            // Multiple local loops must not compete to change the display refresh rate.
            if (widget) setVideoChangeFrameRateStrategy(androidx.media3.common.C.VIDEO_CHANGE_FRAME_RATE_STRATEGY_OFF)
            volume = if (muted) 0f else 1f
            repeatMode = Player.REPEAT_MODE_ONE
            if (muted)
                trackSelectionParameters =
                    trackSelectionParameters
                        .buildUpon()
                        .setTrackTypeDisabled(androidx.media3.common.C.TRACK_TYPE_AUDIO, true)
                        .build()
            setVideoTextureView(texture)
            addListener(
                object : Player.Listener {
                    override fun onRenderedFirstFrame() {
                        texture.animate().alpha(1f).setDuration(120).withEndAction {
                            if (widget && !failed) onCovered(true)
                        }.start()
                    }

                    override fun onPlayerError(error: PlaybackException) {
                        failed = true
                        if (widget) onCovered(false)
                    }

                    override fun onVideoSizeChanged(videoSize: VideoSize) {
                        videoAspect = if (videoSize.height > 0)
                            videoSize.width * videoSize.pixelWidthHeightRatio / videoSize.height else 0f
                        if (videoAspect > 0f && videoAspect.isFinite()) onAspect?.invoke(videoAspect)
                        updateTransform()
                    }
                }
            )
            setMediaItem(
                MediaItem.fromUri(Uri.fromFile(file)),
                if (muted) 0L else positions[file.name] ?: 0L,
            )
            prepare()
            playWhenReady = true
        }
    }
    DisposableEffect(player) {
        // The poster can finish decoding after ExoPlayer reports its size.
        // Reapply the transform when the saved crop changes the texture bounds.
        val listener = android.view.View.OnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> updateTransform() }
        texture.addOnLayoutChangeListener(listener)
        updateTransform()
        onDispose {
            texture.animate().cancel()
            texture.removeOnLayoutChangeListener(listener)
            if (!muted) positions[file.name] = player.currentPosition
            player.clearVideoTextureView(texture)
            player.release()
        }
    }
    AndroidView({ texture }, M.fillMaxSize())
    if (failed) Txt("Video unavailable on this device.", 14, Dark.red)
}

// Widgets share the library. Each widget owns its selection and per-file crop.
@Composable
private fun MediaPager(list: List<String>, enabled: Boolean, play: Boolean, fit: Boolean,
                       muted: Boolean = false, widget: DeckTile? = null,
                       sources: Map<String, SharedArtwork> = emptyMap(), tap: (() -> Unit)? = null) {
    val vm = VM.current
    val selection = if (widget == null) "media" else "widgetMedia.${widget.widgetId}"
    val current = Pref.current[selection]?.takeIf { it in list } ?: Pref.current["media"]
    val savedLayout = if (widget == null) Pref.current["deckLayout"] else null
    val crops = remember(widget?.crops, savedLayout) {
        if (widget != null) org.json.JSONObject(widget.crops)
        else savedLayout?.let { org.json.JSONObject(it).optJSONObject("mediaCrops") }
    }
    val active = Active.current && enabled
    key(list) {
        val count = list.size
        @Composable fun Page(i: Int, playing: Boolean) {
            val id = list[i % count]
            val prefs = Pref.current
            val hash = id.drop(1).substringBefore('_')
            val remote = crops?.optJSONObject(hash)
            val cropKey = if (widget == null) "mediaCrop.$hash" else "widgetCrop.${widget.widgetId}.$hash"
            val revision = remote?.s("revision").orEmpty()
            val local = prefs[cropKey]?.takeIf { it.substringBefore(':') == revision }?.substringAfter(':')
            val crop = when {
                local == "reset" -> null
                local != null -> MediaCrop.decode(local)
                remote != null && !remote.optBoolean("reset") ->
                    MediaCrop(remote.n("x").toFloat(), remote.n("y").toFloat(), remote.n("zoom").toFloat())
                else -> null
            }
            val editor = LocalCropEditor.current
            var frame by remember { mutableStateOf(IntSize.Zero) }
            Box(M.fillMaxSize().onSizeChanged { frame = it }.combinedClickable(
                enabled = active, interactionSource = null, indication = null,
                onLongClickLabel = "Adjust crop", onLongClick = {
                    if (frame.width > 0 && frame.height > 0) {
                        editor.value = CropRequest(id, frame.width.toFloat() / frame.height,
                            crop, fit, cropKey, revision)
                    }
                },
                onClick = { tap?.invoke() },
            )) {
                val shared = sources[id]
                if (shared != null) shared.Draw(fit, crop)
                else if (widget == null || frame != IntSize.Zero) {
                    // In a multi-tile grid the shared owner starts playback once the
                    // selection settles. A swipe preview should only need a poster.
                    Artwork(id, active && play && playing && sources.isEmpty(),
                        fit = fit && crop == null, muted = muted, crop = crop,
                        frame = if (widget == null) IntSize.Zero else frame)
                }
            }
        }
        if (count == 1) {
            Page(0, true)
        } else {
            val pager = rememberPagerState(count * 1000 + list.indexOf(current).coerceAtLeast(0)) {
                count * 2001
            }
            LaunchedEffect(active, current, pager) {
                if (!active) return@LaunchedEffect
                val chosen = list.indexOf(current).coerceAtLeast(0)
                if (pager.settledPage % count != chosen)
                    pager.scrollToPage(pager.settledPage / count * count + chosen)
                snapshotFlow { pager.settledPage }.drop(1).collect { page ->
                    vm.save(selection to list[page % count])
                }
            }
            VerticalPager(pager, M.fillMaxSize(), userScrollEnabled = active) { i ->
                Page(i, pager.settledPage == i && !pager.isScrollInProgress)
            }
        }
    }
}

@Composable
internal fun MediaTile(widget: DeckTile, list: List<String>, sources: Map<String, SharedArtwork>,
                       fit: Boolean, open: () -> Unit) {
    Box(M.fillMaxSize().clipToBounds().clickable(enabled = list.isEmpty(), onClick = open)
        .semantics { contentDescription = "Media library" }, Alignment.Center) {
        if (list.isEmpty()) {
            Texture()
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon("folder", 25, Dark.red)
                Txt("Add media", 13, Dark.text)
            }
        } else MediaPager(list, enabled = true, play = true, fit = fit, muted = true, widget = widget, sources = sources, tap = open)
    }
}

@Composable
fun Media(full: Boolean, expand: (Boolean) -> Unit, sheet: Boolean, openLibrary: () -> Unit) {
    val list = files(Pref.current, "media")
    val amount by
        animateFloatAsState(
            if (full) 1f else 0f,
            tween(320, easing = EaseInOutCubic),
            label = "Media",
        )
    BoxWithConstraints(M.fillMaxSize(), Alignment.Center) {
        val w = minOf(560.dp, maxWidth - 32.dp)
        val h = minOf(330.dp, maxHeight - 80.dp)
        Box(
            M.size(w + (maxWidth - w) * amount, h + (maxHeight - h) * amount)
                .clipToBounds()
                .background(Color.Black)
        ) {
            if (list.isNotEmpty()) {
                Box(M.fillMaxSize()) {
                    MediaPager(list, enabled = !sheet, play = full && amount == 1f, fit = false,
                        tap = { if (full) expand(false) })
                }
            }
            else Txt("Add a GIF, video, or image.", 16, Dark.muted, body, M.align(Alignment.Center))
            if (!full) {
                Spacer(M.matchParentSize().border(6.dp, Color(0xff111114)))
                Row(
                    M.align(Alignment.BottomCenter).fillMaxWidth().padding(14.dp),
                    Arrangement.SpaceBetween,
                ) {
                    Key("Media library", "folder", only = true, click = openLibrary)
                    Key("Fullscreen", "maximize", enabled = list.isNotEmpty(), only = true) {
                        expand(true)
                    }
                }
            }
        }
    }
}

// Position is a fraction of the available overflow, so the same crop adapts to another frame.
internal data class MediaCrop(val x: Float = .5f, val y: Float = .5f, val zoom: Float = 1f) {
    fun encode() = "$x,$y,$zoom"
    companion object {
        fun decode(value: String): MediaCrop {
            val (x, y, zoom) = value.split(',').map { it.toFloat() }
            return MediaCrop(x, y, zoom)
        }
    }

    fun drag(width: Float, height: Float, aspect: Float, dx: Float, dy: Float, factor: Float): MediaCrop {
        val z = (zoom * factor).coerceIn(1f, 5f)
        fun move(pos: Float, delta: Float, base: Float, frame: Float): Float {
            val extra = base * z - frame
            if (extra < .01f) return .5f
            val shift = (pos - .5f) * (base * zoom - frame) * z / zoom
            return (.5f + (shift - delta) / extra).coerceIn(0f, 1f)
        }
        return MediaCrop(move(x, dx, max(width, height * aspect), width),
            move(y, dy, max(height, width / aspect), height), z)
    }
}

// Render at the media aspect and scale one layer for stills, GIFs and playing video alike.
private fun Modifier.cropFrame(crop: MediaCrop?, aspect: Float): Modifier {
    if (crop == null || aspect <= 0 || !aspect.isFinite()) return this
    return layout { measurable, constraints ->
        val w = constraints.maxWidth
        val h = constraints.maxHeight
        val sw = min(w.toFloat(), h * aspect).roundToInt().coerceAtLeast(1)
        val sh = min(h.toFloat(), w / aspect).roundToInt().coerceAtLeast(1)
        val child = measurable.measure(Constraints.fixed(sw, sh))
        val scale = max(w.toFloat() / sw, h.toFloat() / sh) * crop.zoom
        layout(w, h) {
            child.placeWithLayer(0, 0) {
                transformOrigin = TransformOrigin(0f, 0f)
                scaleX = scale
                scaleY = scale
                translationX = (w - sw * scale) * crop.x
                translationY = (h - sh * scale) * crop.y
            }
        }
    }
}

internal data class CropRequest(val id: String, val ratio: Float, val initial: MediaCrop?,
                                val fit: Boolean, val preference: String, val revision: String)

internal val LocalCropEditor = staticCompositionLocalOf<MutableState<CropRequest?>> {
    error("Missing crop editor")
}

@Composable
internal fun CropEditor(request: CropRequest, close: () -> Unit) {
    val (id, ratio, initial, fit) = request
    val vm = VM.current
    var draft by remember(request) { mutableStateOf(initial) }
    var aspect by remember(id) { mutableFloatStateOf(0f) }
    androidx.activity.compose.BackHandler(onBack = close)
    // Stay in the activity's immersive window. Consume touches outside the frame too.
    Box(M.fillMaxSize().background(Color(0xff101114)).pointerInput(Unit) {
        awaitPointerEventScope { while (true) awaitPointerEvent(PointerEventPass.Final) }
    }) {
        Column(M.fillMaxSize().windowInsetsPadding(WindowInsets.displayCutout).padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Txt("Drag to position · Pinch to zoom", 15, Dark.text)
            BoxWithConstraints(M.weight(1f).fillMaxWidth(), Alignment.Center) {
                val width = minOf(maxWidth, maxHeight * ratio)
                Box(M.size(width, width / ratio).background(Color.Black).clipToBounds()
                    .pointerInput(aspect) {
                        if (aspect > 0) detectTransformGestures { _, pan, zoom, _ ->
                            draft = (draft ?: MediaCrop()).drag(size.width.toFloat(), size.height.toFloat(),
                                aspect, pan.x, pan.y, zoom)
                        }
                    }) {
                    Artwork(id, false, fit = fit && draft == null, crop = draft, onAspect = { aspect = it })
                    Canvas(M.fillMaxSize()) {
                        for (i in 1..2) {
                            val x = size.width * i / 3
                            val y = size.height * i / 3
                            drawLine(Color.White.copy(.45f), Offset(x, 0f), Offset(x, size.height))
                            drawLine(Color.White.copy(.45f), Offset(0f, y), Offset(size.width, y))
                        }
                        drawRect(Color.White, style = Stroke(2.dp.toPx()))
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Key("Cancel", click = close)
                Key("Reset") { draft = null }
                for ((label, factor) in listOf("−" to .8f, "+" to 1.25f)) {
                    Key(label, enabled = aspect > 0) {
                        draft = (draft ?: MediaCrop()).drag(ratio * 1000, 1000f, aspect, 0f, 0f, factor)
                    }
                }
                Key("Save", selected = true, enabled = aspect > 0) {
                    vm.save(request.preference to (request.revision + ":" + (draft?.encode() ?: "reset")))
                    close()
                }
            }
        }
    }
}
