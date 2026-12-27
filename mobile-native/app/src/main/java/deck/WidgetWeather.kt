package deck

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import android.os.CancellationSignal
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.core.location.LocationManagerCompat
import kotlinx.coroutines.*
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request
import org.json.JSONObject
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.math.roundToInt

internal data class Weather(val degrees: Int, val code: Int, val sunrise: String)
internal fun weatherData(json: JSONObject): Weather {
    val current = json.getJSONObject("current")
    return Weather(current.getDouble("temperature_2m").roundToInt(), current.getInt("weather_code"),
        json.getJSONObject("daily").getJSONArray("sunrise").optString(0)
            .substringAfter('T', "").take(5).removePrefix("0").ifBlank { "—" })
}

private suspend fun fetchWeather(url: String) = withContext(Dispatchers.IO) {
    Bridge.client.newCall(Request.Builder().url(url).build()).execute().use {
        check(it.isSuccessful)
        JSONObject(it.body!!.string())
    }
}

private data class Place(val name: String, val coords: String)
private fun coords(lat: Double, lon: Double) = String.format(Locale.US, "%.2f,%.2f", lat, lon)

private suspend fun nearby(context: Context): String? {
    if (context.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED)
        return null
    val manager = context.getSystemService(LocationManager::class.java)
    if (!manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) return null
    return withTimeoutOrNull(15000) {
        suspendCancellableCoroutine { result ->
            val cancel = CancellationSignal()
            result.invokeOnCancellation { cancel.cancel() }
            LocationManagerCompat.getCurrentLocation(manager, LocationManager.NETWORK_PROVIDER,
                cancel, androidx.core.content.ContextCompat.getMainExecutor(context)) { location ->
                result.resume(location?.let { coords(it.latitude, it.longitude) })
            }
        }
    }
}

@Composable
internal fun CitySettings(close: () -> Unit) {
    val vm = VM.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf(listOf<Place>()) }
    var status by remember { mutableStateOf("") }
    var locating by remember { mutableStateOf(false) }
    fun select(place: Place, auto: Boolean) {
        vm.save("weatherCity" to place.name, "weatherCoords" to place.coords, "weatherAuto" to auto)
        close()
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed ->
        if (!allowed) status = "Location is off. Search for a city above."
        else scope.launch {
            locating = true
            status = "Finding your location…"
            val point = runCatching { nearby(context) }.getOrNull()
            ensureActive()
            locating = false
            if (point != null) select(Place("Current location", point), true)
            else status = "Location unavailable. Enable location services or search above."
        }
    }
    LaunchedEffect(query) {
        results = emptyList()
        status = ""
        if (query.trim().length < 2) return@LaunchedEffect
        delay(350)
        status = "Searching…"
        try {
            val url = "https://geocoding-api.open-meteo.com/v1/search".toHttpUrl().newBuilder()
                .addQueryParameter("name", query.trim()).addQueryParameter("count", "6").build()
            results = fetchWeather(url.toString()).rows("results").map {
                Place(listOf(it.s("name"), it.s("admin1"), it.s("country")).filter(String::isNotEmpty)
                    .distinct().joinToString(", "), coords(it.getDouble("latitude"), it.getDouble("longitude")))
            }
            status = if (results.isEmpty()) "No cities found." else ""
        } catch (e: Exception) {
            ensureActive()
            status = "City search unavailable. Check your connection."
        }
    }
    Sheet("City", close) {
        Field("Search city", query, placeholder = "Enter a city name") { query = it.take(80) }
        if (status.isNotEmpty()) Txt(status, 13, C.muted, lines = 2)
        results.forEach { place -> Key(place.name, enabled = !locating) { select(place, false) } }
        Txt(Pref.current["weatherCity"] ?: "Choose a location for weather widgets.")
        Txt("Open-Meteo receives your search or approximate coordinates for forecasts.", 12, C.muted, lines = 2)
        Key("Use my location", enabled = !locating) { permission.launch(Manifest.permission.ACCESS_COARSE_LOCATION) }
        if (!Pref.current["weatherCoords"].isNullOrBlank()) Key("Turn off weather") {
            select(Place("Weather off", ""), false)
        }
    }
}

internal data class Forecast(val location: String, val auto: Boolean, val weather: Weather, val expires: Long)

@Composable
internal fun widgetWeather(enabled: Boolean): Weather? {
    val prefs = Pref.current
    val context = LocalContext.current
    val saved = prefs["weatherCoords"].orEmpty()
    val auto = prefs["weatherAuto"] == "true"
    val active = enabled && Active.current && saved.isNotEmpty()
    val vm = VM.current
    fun cached() = vm.forecast?.takeIf { it.location == saved && it.auto == auto &&
        it.expires > android.os.SystemClock.elapsedRealtime() }
    var weather by remember(saved, auto) { mutableStateOf(cached()?.weather) }
    LaunchedEffect(active, saved, auto) {
        while (active) {
            // Swiping away and back must not trigger another location fix or HTTP request.
            val hit = cached()
            if (hit != null) {
                weather = hit.weather
                delay(hit.expires - android.os.SystemClock.elapsedRealtime())
                continue
            }
            try {
                val point = if (auto) nearby(context) else saved
                if (point == null) weather = null else {
                    val (lat, lon) = point.split(',')
                    val url = "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon" +
                        "&current=temperature_2m,weather_code&daily=sunrise&timezone=auto&forecast_days=1"
                    val fresh = weatherData(fetchWeather(url))
                    weather = fresh
                    vm.forecast = Forecast(saved, auto, fresh, android.os.SystemClock.elapsedRealtime() + 900000L)
                }
            } catch (e: Exception) { ensureActive() }
            delay(if (weather == null) 60000L else 900000L)
        }
    }
    return weather
}
