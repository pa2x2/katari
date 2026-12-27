package app.katari.sync.server.localtitle.editor

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.Socket
import java.net.SocketAddress
import java.time.Duration
import javax.net.SocketFactory

/**
 * Gets pictures from other sites for the page titles are edited on, since browsers don't let a page read those itself.
 * Only from the internet: whoever has an account here could otherwise look into the network the server is in.
 */
class LinkedPictures {
    private val client = OkHttpClient.Builder()
        .socketFactory(InternetSockets)
        // One would open the connections in the place of those sockets
        .proxy(Proxy.NO_PROXY)
        .callTimeout(Duration.ofSeconds(30))
        .build()

    /** What is at [address], which may be anything; null when it gives nothing, or too much for a picture. */
    suspend fun get(address: String): ByteArray? {
        val url = address.toHttpUrlOrNull() ?: return null
        val request = Request.Builder().url(url).header("User-Agent", "katari-sync-server").header("Accept", "image/*")
        return withContext(Dispatchers.IO) {
            try {
                client.newCall(request.build()).execute().use { it.bytes() }
            } catch (_: IOException) {
                null
            }
        }
    }

    private fun Response.bytes(): ByteArray? {
        if (!isSuccessful) return null
        val source = body.source()
        return if (source.request(MAX_BYTES + 1)) null else source.readByteArray()
    }

    private companion object {
        const val MAX_BYTES = 30L * 1024 * 1024
    }
}

/**
 * Sockets that open no connection but to the internet. Checked here, that holds for what a name stands for at that
 * moment, and for wherever a site leads on to.
 */
private object InternetSockets : SocketFactory() {
    override fun createSocket(): Socket = object : Socket() {
        override fun connect(endpoint: SocketAddress, timeout: Int) {
            val address = (endpoint as InetSocketAddress).address
            if (address?.isOnInternet != true) throw IOException("Not on the internet")
            super.connect(endpoint, timeout)
        }
    }

    // OkHttp only asks for sockets that it connects itself
    override fun createSocket(host: String, port: Int) = throw UnsupportedOperationException()
    override fun createSocket(host: String, port: Int, localHost: InetAddress, localPort: Int) =
        throw UnsupportedOperationException()
    override fun createSocket(host: InetAddress, port: Int) = throw UnsupportedOperationException()
    override fun createSocket(address: InetAddress, port: Int, localAddress: InetAddress, localPort: Int) =
        throw UnsupportedOperationException()
}

/** Whether the address isn't one of this machine, its network, or anything else set apart by the IANA. */
internal val InetAddress.isOnInternet: Boolean
    get() {
        val bytes = address.map { it.toInt() and 0xFF }
        val (first, second) = bytes
        if (this !is Inet4Address) {
            // 2000::/3 has all that is given out. 2002::/16 and 2001::/32 stand for IPv4 addresses, of any kind.
            return first in 0x20..0x3F && bytes.take(2) != listOf(0x20, 0x02) &&
                bytes.take(4) != listOf(0x20, 0x01, 0, 0)
        }
        return when (first) {
            0, 10, 127 -> false
            100 -> second !in 64..127
            169 -> second != 254
            172 -> second !in 16..31
            192 -> second != 168 && !(second == 0 && bytes[2] == 0)
            198 -> second !in 18..19
            else -> first < 224
        }
    }
