package deck

import android.app.*
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color as Ink
import org.json.JSONObject
import android.content.Intent
import android.graphics.*
import android.os.*
import android.view.*
import androidx.datastore.preferences.core.*
import java.io.File
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first

/** Debug-only. All synthetic input stays within this instrumentation's own QA activity. */
class DeviceChecks : Instrumentation() {
    lateinit var args: Bundle
    lateinit var screen: Activity

    override fun onCreate(arguments: Bundle) {
        args = arguments
        start()
    }

    override fun onStart() {
        val report = Bundle()
        try {
            if (args.getString("legacyMedia") == "true") {
                checkLegacyMedia(report)
                finish(-1, report)
                return
            }
            if (args.getString("grid") == "true") {
                checkGrid(report)
                finish(-1, report)
                return
            }
            if (args.getString("tasks") == "true") {
                checkTasks(report)
                finish(-1, report)
                return
            }
            if (args.getString("calendar") == "true") {
                checkCalendar(report)
                finish(-1, report)
                return
            }
            if (args.getString("album") == "true") {
                checkAlbum(report)
                finish(-1, report)
                return
            }
            if (args.getString("widgets") == "true") {
                checkWidgets(report)
                finish(-1, report)
                return
            }
            runBlocking {
                val usb = Bridge()
                check(usb.get("/connection").rows("shortcuts").isNotEmpty())
                report.putString("USB", "OK")
                check(usb.get("/media").s("source") == "Test player")
                targetContext.store.edit { p ->
                    p.clear()
                    val clip = File(targetContext.filesDir, "art/vtest_clip.mp4")
                    if (clip.exists()) {
                        p[stringPreferencesKey("mediaItems")] = clip.name
                        p[stringPreferencesKey("media")] = clip.name
                    }
                }
            }
            screen =
                startActivitySync(
                    Intent(targetContext, MainActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            sleep(2200)
            capture("dock")
            swipe(760, 635, 760, 713)
            capture("hide")
            swipe(760, 706, 760, 550)
            capture("show")
            swipe(1280, 300, 240, 300)
            capture("music")
            tap(520, 510)
            tap(358, 510)
            tap(715, 510)
            swipe(465, 360, 945, 360)
            swipe(975, 510, 1210, 510)
            tap(1210, 136)
            capture("lyrics")
            runOnMainSync { (screen as MainActivity).onBackPressedDispatcher.onBackPressed() }
            sleep(500)
            tap(640, 645)
            capture("clock")
            repeat(faces.size - 1) {
                swipe(710, 448, 710, 64)
                capture("face$it")
            }
            // Clock is already fullscreen when selected.
            capture("full")
            tap(750, 300)
            tap(802, 644)
            capture("media")
            tap(1220, 490)
            capture("video")
            tap(750, 300)
            tap(963, 645)
            capture("monitor")
            tap(1125, 645)
            capture("metrics")
            tap(1390, 360)
            capture("processes")
            tap(1390, 460)
            capture("pad")
            tap(1242, 645)
            capture("menu")
            runOnMainSync { screen.recreate() }
            sleep(1200)
            report.putString("gestures", "completed; inspect captures")
        } catch (e: Throwable) {
            report.putString("failure", e.stackTraceToString().take(1200))
        }
        finish(if (report.containsKey("failure")) 0 else -1, report)
    }

    // Exercise Oreo decoders even on newer test phones, without starting the bridge.
    private fun checkLegacyMedia(report: Bundle) {
        check(targetContext.packageName.endsWith(".qa"))
        val file = File(targetContext.cacheDir, "media-check")
        val size = androidx.compose.ui.unit.IntSize.Zero
        for (format in listOf("gif", "webp")) {
            targetContext.assets.open("test.$format").use { input ->
                file.outputStream().use { input.copyTo(it) }
            }
            val still = legacyBitmap(file, 4)
            check(still.width == 4 && still.height == 4)
            still.recycle()
            val drawable = legacyDrawable(targetContext.resources, file, size, false, 1f, 8, true)
            check(drawable is com.github.penfeizhou.animation.FrameAnimationDrawable<*>)
            val decoder = drawable.frameSeqDecoder
            check(decoder.frameCount == 2)
            check(decoder.getFrameBitmap(1) != null)
            report.putString(format, "OK")
        }
        val bitmap = Bitmap.createBitmap(80, 40, Bitmap.Config.ARGB_8888)
        file.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it)) }
        androidx.exifinterface.media.ExifInterface(file.path).apply {
            setAttribute(androidx.exifinterface.media.ExifInterface.TAG_ORIENTATION, "6")
            saveAttributes()
        }
        val rotated = legacyBitmap(file, 20)
        check(rotated.width == 10 && rotated.height == 20)
        report.putString("rotatedJPEG", "OK")
    }

    private fun checkGrid(report: Bundle) {
        check(targetContext.packageName.endsWith(".qa"))
        val tiles = (0 until 32).joinToString(",") { i ->
            val angle = if (i < 4) i * 90 else 0
            val action = if (i in 4..7) "Time" else "Stopwatch"
            """{"action":"$action","label":"Cell ${i+1}","color":"Mint","x":${i%8},"y":${i/8},"w":1,"h":1,"rotation":$angle}"""
        }
        val layout = """{"version":1,"pages":[{"type":"Grid","name":"Custom","visible":true,"tiles":[$tiles]}]}"""
        runBlocking {
            targetContext.store.edit {
                it[stringPreferencesKey("deckLayout")] = layout
                it[stringPreferencesKey("ink")] = "#b7f2ca"
            }
        }
        screen = startActivitySync(Intent(targetContext, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        sleep(2400)
        val w = screen.window.decorView.width
        val h = screen.window.decorView.height
        capture("grid-open")
        swipe(w/2, h*9/10, w/2, h-2)
        capture("grid-full")
        swipe(w/2, h-12, w/2, h*2/3)
        capture("grid-restored")
        report.putString("grid", "Captured 8 x 4 grid before, during and after full screen")
    }

    private fun checkTasks(report: Bundle) {
        check(targetContext.packageName.endsWith(".qa"))
        val reading = Reading(JSONObject("""{"count":1,"groups":[{"name":"Sample task","members":[
            {"name":"Sample task","pid":12345,"start":99,"endable":true}]}]}"""))
        screen = startActivitySync(Intent(targetContext, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        runOnMainSync {
            val activity = screen as MainActivity
            val model = androidx.lifecycle.ViewModelProvider(activity)[Deck::class.java]
            activity.setContent {
                CompositionLocalProvider(VM provides model, Link provides Bridge(1)) {
                    Processes(reading)
                }
            }
        }
        sleep(1600)
        fun find(text: String): android.view.accessibility.AccessibilityNodeInfo {
            // Compose exposes virtual children. Some Android versions do not index
            // them for findAccessibilityNodeInfosByText.
            fun match(node: android.view.accessibility.AccessibilityNodeInfo): android.view.accessibility.AccessibilityNodeInfo? {
                if (node.text?.contains(text) == true || node.contentDescription?.contains(text) == true) return node
                for (index in 0 until node.childCount) {
                    val child = node.getChild(index) ?: continue
                    match(child)?.let { return it }
                }
                return null
            }
            repeat(24) {
                val root = uiAutomation.rootInActiveWindow
                if (root?.packageName?.toString() == targetContext.packageName)
                    match(root)?.let { return it }
                sleep(150)
            }
            error("Missing task control $text")
        }
        fun click(text: String) {
            var node = find(text)
            while (!node.isClickable) node = checkNotNull(node.parent)
            check(node.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK))
            sleep(900)
        }
        capture("tasks")
        click("Sample task")
        find("PID 12345")
        click("Force kill")
        find("Unsaved work")
        click("Cancel")
        find("Force kill")
        report.putString("tasks", "Task dialog, PID, force confirmation and cancel passed")
    }

    private fun checkCalendar(report: Bundle) {
        check(targetContext.packageName.endsWith(".qa"))
        screen = startActivitySync(Intent(targetContext, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        runOnMainSync {
            (screen as MainActivity).setContent {
                val now = java.time.ZonedDateTime.parse("2026-12-23T14:32:00+05:30")
                Column(M.fillMaxSize()) {
                    calendarFaces.drop(1).chunked(3).forEach { row ->
                        Row(M.weight(1f)) {
                            row.forEach { face ->
                                Box(M.weight(1f)) { CalendarArtwork(face, now, "14:32", Weather(23,61,"7:46")) }
                            }
                        }
                    }
                }
            }
        }
        sleep(1800)
        capture("calendar")
        report.putString("calendar", "Six faces rendered")
    }

    private fun checkAlbum(report: Bundle) {
        check(targetContext.packageName.endsWith(".qa"))
        val received = java.util.concurrent.CopyOnWriteArrayList<String>()
        val changes = java.util.concurrent.CopyOnWriteArrayList<Int>()
        val bitmap = Bitmap.createBitmap(400, 400, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.rgb(23, 44, 89))
        val paint = Paint().apply { color = Color.rgb(255, 152, 65) }
        canvas.drawCircle(200f, 180f, 95f, paint)
        val bytes = java.io.ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 90, bytes)
        val data = JSONObject().put("title", "Test track").put("artist", "ZweiScreen QA")
            .put("length", 258000000).put("position", 161000000)
            .put("status", "Playing").put("previous", true).put("next", true).put("toggle", true)
            .put("art", "data:image/jpeg;base64," + android.util.Base64.encodeToString(bytes.toByteArray(), 2))
        screen = startActivitySync(Intent(targetContext, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        runOnMainSync {
            (screen as MainActivity).setContent {
                CompositionLocalProvider(Active provides true) {
                    HorizontalPager(rememberPagerState(1) { 3 }) { page ->
                        if (page == 1) Box(M.fillMaxSize(), Alignment.Center) {
                            Box(M.fillMaxHeight(.9f).aspectRatio(1f).then(faceSwipe { changes.add(it) }).frame(Ink.Black, C.line, clipContent = true)) {
                                AlbumTile(Reading(data), args.getString("face", "cover"), Ink(0xffff6644), "", false, false) { received.add(it) }
                            }
                        }
                    }
                }
            }
        }
        sleep(1800)
        val w = screen.window.decorView.width
        val y = screen.window.decorView.height / 2
        capture("album")
        swipe(w/2, y*3/2, w/2, y/2)
        swipe(w/2, y/2, w/2, y*3/2)
        check(changes.toList() == listOf(1, -1)) { changes.toString() }
        swipe(w/3, y, w*2/3, y)
        swipe(w*2/3, y, w/3, y)
        tap(w/2, y)
        check(received.toList() == listOf("Previous", "Next", "Pause")) { received.toString() }
        report.putString("album", received.toString())
    }

    // Run only in the isolated .qa app. Use two synthetic images, never phone media.
    private fun checkWidgets(report: Bundle) {
        check(targetContext.packageName.endsWith(".qa"))
        val ids = listOf("itest_wide.png", "itest_tall.png")
        val dir = File(targetContext.filesDir, "art").also { it.mkdirs() }
        ids.forEachIndexed { i, id ->
            val image = Bitmap.createBitmap(if (i == 0) 320 else 100, 180, Bitmap.Config.ARGB_8888)
            image.eraseColor(if (i == 0) Color.CYAN else Color.YELLOW)
            File(dir, id).outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
            image.recycle()
        }
        val layout = """{"version":1,"pages":[{"type":"Grid","name":"Custom","visible":true,"tiles":[
            {"action":"Media","label":"","color":"Dock","x":0,"y":0,"w":3,"h":3},
            {"action":"Stopwatch","label":"","color":"Dock","x":3,"y":0,"w":1,"h":1},
            {"action":"Open Music","label":"","color":"Dock","x":4,"y":0,"w":1,"h":1},
            {"action":"Open Monitor","label":"","color":"Dock","x":5,"y":0,"w":1,"h":1},
            {"action":"Open Media","label":"","color":"Dock","x":3,"y":1,"w":2,"h":1},
            {"action":"Media library","label":"","color":"Dock","x":5,"y":1,"w":1,"h":1},
            {"action":"Terminal","label":"","color":"Dock","x":3,"y":2,"w":1,"h":1},
            {"action":"Browser","label":"","color":"Dock","x":4,"y":2,"w":1,"h":1},
            {"action":"Date","label":"","color":"Dock","x":5,"y":2,"w":1,"h":1}
        ]},{"type":"Media","name":"Media","visible":true,"tiles":[]}]}"""
        runBlocking {
            targetContext.store.edit { p ->
                p[stringPreferencesKey("deckLayout")] = layout
                p[stringPreferencesKey("mediaItems")] = ids.joinToString("|")
                p[stringPreferencesKey("media")] = ids.first()
            }
        }
        screen = startActivitySync(Intent(targetContext, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        sleep(2200)
        val w = screen.window.decorView.width
        val h = screen.window.decorView.height
        fun selected() = runBlocking { targetContext.store.data.first()[stringPreferencesKey("media")] }
        capture("widgets")
        swipe(w/4, h*2/3, w/4, h/4)
        capture("tall")
        check(selected() == ids.last()) { "Swipe up did not select the second image" }
        tap(w/4, h/2)
        capture("library")
        runOnMainSync { (screen as MainActivity).onBackPressedDispatcher.onBackPressed() }
        sleep(400)
        tap(w*2/3, h/2)
        capture("normal-media")
        check(selected() == ids.last()) { "Opening Media lost the tile selection" }
        runOnMainSync { (screen as MainActivity).onBackPressedDispatcher.onBackPressed() }
        sleep(650)
        swipe(w/4, h/4, w/4, h*2/3)
        check(selected() == ids.first()) { "Swipe down did not restore the first image" }
        tap(w*7/12, h/4)
        capture("stopwatch")
        report.putString("widgets", "Shared selection and both swipe directions passed")
    }

    fun sleep(ms: Long) = SystemClock.sleep(ms)

    fun capture(name: String) {
        val v = screen.window.decorView
        val image = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
        val latch = java.util.concurrent.CountDownLatch(1)
        PixelCopy.request(
            screen.window,
            image,
            { latch.countDown() },
            Handler(Looper.getMainLooper()),
        )
        latch.await(3, java.util.concurrent.TimeUnit.SECONDS)
        File(targetContext.cacheDir, "$name.jpg").outputStream().use {
            image.compress(Bitmap.CompressFormat.JPEG, 85, it)
        }
        image.recycle()
    }

    fun tap(x: Int, y: Int) = swipe(x, y, x, y, 1)

    fun swipe(x: Int, y: Int, u: Int, v: Int, n: Int = 15) {
        val t = SystemClock.uptimeMillis()
        for (i in 0..n) {
            runOnMainSync {
                val e =
                    MotionEvent.obtain(
                        t,
                        SystemClock.uptimeMillis(),
                        when (i) {
                            0 -> 0
                            n -> 1
                            else -> 2
                        },
                        x + (u - x) * i.toFloat() / n,
                        y + (v - y) * i.toFloat() / n,
                        0,
                    )
                e.source = InputDevice.SOURCE_TOUCHSCREEN
                screen.dispatchTouchEvent(e)
                e.recycle()
            }
            sleep(20)
        }
        sleep(850)
    }
}
