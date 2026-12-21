package deck

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Binder
import android.os.Bundle
import android.util.Base64
import java.io.IOException
import java.net.*
import java.security.KeyStore
import java.security.cert.CertificateFactory
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import javax.net.ssl.*
import okhttp3.*

private const val NAME = "zweiscreen.invalid"
private const val PORT = 8767
private const val PREF = "desktop"

// ADB supplies credentials directly. Other apps sharing the reverse port cannot fetch them.
class PairingProvider : ContentProvider() {
    override fun onCreate(): Boolean {
        val prefs = requireNotNull(context).getSharedPreferences(PREF, Context.MODE_PRIVATE)
        prefs.getString("pair", null)?.let { Transport.configure(it) }
        return true
    }

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle {
        check(Binder.getCallingUid() == 2000 && method == "pair")
        val prefs = requireNotNull(context).getSharedPreferences(PREF, Context.MODE_PRIVATE)
        if (prefs.getString("pair", null) != arg) {
            Transport.configure(requireNotNull(arg))
            check(prefs.edit().putString("pair", arg).commit())
        }
        Transport.usbAttached()
        return Bundle().apply { putBoolean("paired", true) }
    }

    override fun query(uri: Uri, p: Array<out String>?, s: String?, a: Array<out String>?, o: String?) = null
    override fun getType(uri: Uri) = null
    override fun insert(uri: Uri, values: ContentValues?) = null
    override fun delete(uri: Uri, s: String?, a: Array<out String>?) = 0
    override fun update(uri: Uri, v: ContentValues?, s: String?, a: Array<out String>?) = 0
}

internal object Transport {
    @Volatile var client = Bridge.client
        private set
    @Volatile private var wireless = false

    fun usbAttached() { wireless = false }

    fun configure(pair: String) {
        val (key, der, address) = pair.split(',')
        val cert = CertificateFactory.getInstance("X.509")
            .generateCertificate(Base64.decode(der, Base64.DEFAULT).inputStream())
        val store = KeyStore.getInstance(KeyStore.getDefaultType()).apply {
            load(null)
            setCertificateEntry("desktop", cert)
        }
        val trust = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm())
            .apply { init(store) }.trustManagers.single() as X509TrustManager
        val tls = SSLContext.getInstance("TLS").apply { init(null, arrayOf(trust), null) }
        val discovery = DesktopAddress(address, der.takeLast(24))
        client = Bridge.client.newBuilder()
            .connectionPool(ConnectionPool())
            .sslSocketFactory(tls.socketFactory, trust)
            .dns(discovery)
            .connectTimeout(1500, TimeUnit.MILLISECONDS)
            .addNetworkInterceptor { chain ->
                chain.request().tag(AtomicBoolean::class.java)?.set(true)
                chain.proceed(chain.request())
            }
            .addInterceptor { chain ->
                val original = chain.request()
                val first = wireless
                fun attempt(wifi: Boolean): Response {
                    val sent = AtomicBoolean()
                    val request = original.newBuilder().tag(AtomicBoolean::class.java, sent)
                    if (wifi) {
                        request.url(original.url.newBuilder().scheme("https").host(NAME).port(PORT).build())
                            .removeHeader("Host").removeHeader("Connection").header("X-Zwei-Key", key)
                    }
                    try {
                        return chain.proceed(request.build()).also { wireless = wifi }
                    } catch (e: IOException) {
                        if (wifi) discovery.expire()
                        // A command may already have run. Never send it a second time.
                        if (sent.get() && original.method != "GET") throw UncertainDelivery(e)
                        throw e
                    }
                }
                try {
                    attempt(first)
                } catch (e: IOException) {
                    if (chain.call().isCanceled() || e is UncertainDelivery) throw e
                    attempt(!first)
                }
            }.build()
    }

    private class UncertainDelivery(cause: IOException) : IOException(cause)
}

// Discovery is only needed after a failed LAN connection. TLS verifies the answer.
private class DesktopAddress(private val initial: String, id: String) : Dns {
    private val query = "ZweiScreen/1/$id".toByteArray()
    private var cached = initial
    private var nextLookup = 0L

    @Synchronized fun expire() { cached = "" }

    @Synchronized override fun lookup(hostname: String): List<InetAddress> {
        if (hostname != NAME) return Dns.SYSTEM.lookup(hostname)
        val now = System.nanoTime()
        if (cached.isEmpty() && now >= nextLookup) {
            nextLookup = now + TimeUnit.SECONDS.toNanos(4)
            try {
                DatagramSocket().use { socket ->
                    socket.broadcast = true
                    socket.soTimeout = 650
                    socket.send(DatagramPacket(query, query.size, InetAddress.getByName("255.255.255.255"), PORT))
                    val reply = DatagramPacket(ByteArray(128), 128)
                    socket.receive(reply)
                    if (reply.port == PORT && reply.data.copyOf(reply.length).contentEquals(query))
                        cached = reply.address.hostAddress.orEmpty()
                }
            } catch (_: IOException) { /* Broadcast may be blocked on this network. */ }
        }
        val ip = cached.ifEmpty { initial }
        if (ip.isEmpty()) throw UnknownHostException(NAME)
        return listOf(InetAddress.getByName(ip))
    }
}
