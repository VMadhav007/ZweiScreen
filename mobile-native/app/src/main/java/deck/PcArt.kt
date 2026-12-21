package deck

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONObject

internal val destinations = listOf("background", "media")
private val hashPattern = Regex("[a-f0-9]{64}")

internal data class PcFile(val hash: String, val name: String, val bytes: Long,
                           val movie: Boolean, val targets: Map<String, String>) {
    val id = (if (movie) "v" else "i") + hash + "_" + name
}

internal fun pcFile(row: JSONObject): PcFile {
    val hash = row.getString("id")
    val name = row.getString("name")
    val bytes = row.getLong("size")
    require(hashPattern.matches(hash) && bytes in 1..1073741824L)
    require(name.isNotBlank() && name.toByteArray().size <= 180 &&
        name.none { it in "/\\|\u0000" || it.isISOControl() })
    val targets = row.getJSONObject("targets")
    return PcFile(hash, name, bytes, row.s("mime") == "video/mp4",
        destinations.associateWith { targets.s(it) }.filterValues { it.isNotEmpty() })
}

private suspend fun download(bridge: Bridge, item: PcFile, dest: File) {
    val dir = requireNotNull(dest.parentFile)
    if (dir.usableSpace < item.bytes + 8L * 1024 * 1024) throw IOException("Not enough phone storage")
    val tmp = File.createTempFile("pc-", ".part", dir)
    try {
        val digest = MessageDigest.getInstance("SHA-256")
        Transport.client.newCall(bridge.request("/art/" + item.hash)).execute().use { response ->
            val body = response.body ?: throw IOException()
            if (!response.isSuccessful || body.contentLength() != item.bytes) throw IOException()
            val input = body.byteStream()
            tmp.outputStream().use { output ->
                val buffer = ByteArray(128 * 1024)
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val n = input.read(buffer)
                    if (n < 0) break
                    output.write(buffer, 0, n)
                    digest.update(buffer, 0, n)
                }
            }
        }
        val hash = digest.digest().joinToString("") { "%02x".format(it) }
        if (tmp.length() != item.bytes || hash != item.hash) throw IOException()
        validateArt(tmp, item.movie)
        if (!tmp.renameTo(dest)) throw IOException()
    } finally {
        tmp.delete()
    }
}

// Only a new desktop revision may change phone selections or restore a locally deleted item.
internal suspend fun Context.pullArt(bridge: Bridge, art: JSONObject, progress: (String) -> Unit): String? =
    withContext(Dispatchers.IO) {
        val dir = File(filesDir, "art")
        val before = store.data.first()
        val active = art.optJSONObject("active") ?: JSONObject()
        var changed = 0
        var failure: String? = null
        val items = art.rows("items").map(::pcFile)
        for (item in items) {
            val pending = item.targets.filter { (kind, revision) ->
                before[stringPreferencesKey("pc.$kind.${item.hash}")] != revision
            }
            if (pending.isEmpty()) continue
            try {
                val file = File(dir, item.id)
                if (!file.exists() || file.length() != item.bytes) {
                    dir.mkdirs()
                    withContext(Dispatchers.Main) { progress("Receiving " + item.name) }
                    download(bridge, item, file)
                }
                store.edit { prefs ->
                    for ((kind, revision) in pending) {
                        val key = stringPreferencesKey("${kind}Items")
                        val list = prefs[key].orEmpty().split('|').filter { it.isNotEmpty() }
                        if (item.id !in list) prefs[key] = (list + item.id).joinToString("|")
                        prefs[stringPreferencesKey("pc.$kind.${item.hash}")] = revision
                        val choice = active.optJSONObject(kind)
                        val current = stringPreferencesKey(kind)
                        if ((choice?.s("id") == item.hash && choice.s("revision") == revision) ||
                            (kind == "media" && prefs[current].isNullOrEmpty())) {
                            prefs[current] = item.id
                            if (kind == "media") prefs[stringPreferencesKey("mediaSelection")] = revision
                        }
                    }
                }
                changed++
            } catch (e: Exception) {
                currentCoroutineContext().ensureActive()
                failure = if (e.message == "Not enough phone storage") e.message
                          else "Could not import ${item.name}. Check connection or file format."
            }
        }
        val background = active.optJSONObject("background")
        val plain = stringPreferencesKey("pc.plain")
        if (background != null && background.s("id") == "" &&
            background.s("revision") != before[plain]) {
            store.edit {
                it[stringPreferencesKey("background")] = ""
                it[plain] = background.s("revision")
            }
            changed++
        }
        failure ?: if (changed > 0) "Layout and media refreshed" else null
    }
