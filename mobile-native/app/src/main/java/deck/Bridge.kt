package deck

import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.*
import okhttp3.*
import org.json.JSONObject

fun JSONObject.s(k: String) = if (isNull(k)) "" else optString(k)

fun JSONObject.n(k: String) = optDouble(k, 0.0)

fun JSONObject.rows(k: String) =
    optJSONArray(k)?.let { a -> List(a.length()) { a.getJSONObject(it) } }.orEmpty()

class BridgeError(val status: Int, message: String) : IOException(message)

// Per polling loop. Only reuse immutable feed data, never command or layout responses.
internal class FeedDecoder {
    private var previous: String? = null
    private var parsed: JSONObject? = null

    fun decode(body: String): JSONObject {
        if (body == previous) return checkNotNull(parsed)
        val data = JSONObject(body)
        previous = body.takeIf { it.length <= 128 * 1024 }
        parsed = if (previous == null) null else data
        return data
    }
}

class Bridge(port: Int = 8765) {
    private val host = "127.0.0.1:$port"

    companion object {
        val client =
            OkHttpClient.Builder()
                .proxy(java.net.Proxy.NO_PROXY)
                .followRedirects(false)
                .followSslRedirects(false)
                .retryOnConnectionFailure(false)
                .readTimeout(50, TimeUnit.SECONDS)
                .build()
    }

    fun request(path: String, fields: List<Pair<String, String>>? = null, layoutDigest: String? = null): Request {
        return Request.Builder()
            .url("http://$host$path")
            .header("Host", host)
            .header("X-PhoneDeck", "app")
            // The Python handler closes HTTP/1.0 replies. Only mouse batches use HTTP/1.1.
            .header("Connection", if (path == "/mouse") "keep-alive" else "close")
            .apply {
                if (!layoutDigest.isNullOrEmpty()) header("X-Phone-Layout", layoutDigest)
                if (path == "/layout") {
                    header("X-Zwei-Art", "1")
                    header("X-Layout-Sync", "1")
                }
                if (fields != null)
                    post(
                        FormBody.Builder().apply { fields.forEach { (k, v) -> add(k, v) } }.build()
                    )
            }
            .build()
    }

    suspend fun get(path: String, fields: List<Pair<String, String>>? = null, layoutDigest: String? = null): JSONObject =
        query(path, fields, null, layoutDigest)

    internal suspend fun poll(path: String, decoder: FeedDecoder): JSONObject =
        query(path, null, decoder)

    private suspend fun query(path: String, fields: List<Pair<String, String>>?, decoder: FeedDecoder?, layoutDigest: String? = null) =
        execute(request(path, fields, layoutDigest),
            when {
                    path.startsWith("/refresh?") -> 22000L
                    path.startsWith("/media/events") -> 18000L
                    path == "/mouse" -> 3500L
                    fields != null && path in listOf("/monitor", "/devices") -> 50000L
                    else -> 9000L
                }, decoder
        )

    private suspend fun execute(request: Request, ms: Long, decoder: FeedDecoder?): JSONObject =
        suspendCancellableCoroutine { cont ->
            val call = Transport.client.newCall(request)
            call.timeout().timeout(ms, TimeUnit.MILLISECONDS)
            cont.invokeOnCancellation { call.cancel() }
            call.enqueue(
                object : Callback {
                    override fun onFailure(call: Call, e: IOException) {
                        cont.resumeWithException(
                            IOException(
                                "Desktop unavailable. Check USB or shared Wi-Fi and the PC bridge.",
                                e,
                            )
                        )
                    }

                    override fun onResponse(call: Call, response: Response) {
                        try {
                            val data =
                                response.use {
                                    val body = it.body?.string().orEmpty()
                                    if (!it.isSuccessful)
                                        throw BridgeError(
                                            it.code,
                                            runCatching { JSONObject(body).getString("error") }
                                                .getOrDefault("Desktop error ${it.code}"),
                                        )
                                    decoder?.decode(body) ?: JSONObject(body)
                                }
                            cont.resume(data)
                        } catch (e: Exception) {
                            cont.resumeWithException(e)
                        }
                    }
                }
            )
        }

    suspend fun send(path: String, fields: List<Pair<String, String>>): JSONObject {
        val token = get("/connection").getString("token")
        return get(path, fields + ("token" to token))
    }
}
