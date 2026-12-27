package app.katari.sync.server

import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.SocketException
import java.nio.file.Files
import java.nio.file.Path

/**
 * What the log tells whoever started the server listening on [host] and [port] once it serves: where a browser opens
 * it, and while no account exists, the [setupCode] that creates the admin account there, set apart from the lines
 * around it so it is found in a container's log.
 */
internal fun startupNotice(host: String, port: Int, setupCode: String?): String {
    val address = browserAddress(host, port)
    if (setupCode == null) return "Serving on ${address.url}"
    val opens = if (address.hasOtherNames) "${address.url} (or this machine's name)" else address.url
    return """
        |Katari sync server ${ServerVersion.name} is running.
        |  Open $opens in a browser
        |  and create the admin account with the setup code $setupCode.
        |  A restart before that makes a new code.
    """.trimMargin()
}

private class BrowserAddress(val url: String, val hasOtherNames: Boolean)

/**
 * A server bound to every address is named by the address this machine reaches other networks from. In a container
 * that address is the container's own, which nothing outside reaches, and the port is the one inside it, so the
 * machine is named as the guide names it.
 */
private fun browserAddress(host: String, port: Int): BrowserAddress {
    val bound = InetAddress.getByName(host)
    val address = when {
        bound.isLoopbackAddress -> return BrowserAddress("http://localhost:$port", hasOtherNames = false)
        !bound.isAnyLocalAddress -> bound
        inContainer() -> null
        else -> outgoingAddress()
    }
    return address?.let { BrowserAddress("http://${it.urlHost}:$port", hasOtherNames = true) }
        ?: BrowserAddress("http://<machine>:$port", hasOtherNames = false)
}

private val InetAddress.urlHost: String
    get() = hostAddress.let { if (':' in it) "[${it.substringBefore('%')}]" else it }

private fun inContainer(): Boolean = CONTAINER_MARKERS.any { Files.exists(Path.of(it)) }

/**
 * The local address of a route to a documentation address (RFC 5737). Connecting a datagram socket only picks the
 * route; nothing is sent. Null on a machine with no route out.
 */
private fun outgoingAddress(): InetAddress? = try {
    DatagramSocket().use { socket ->
        // Given the address and port apart, connect fails with an UncheckedIOException instead
        socket.connect(InetSocketAddress(InetAddress.getByAddress(ROUTE_PROBE), ROUTE_PROBE_PORT))
        socket.localAddress.takeUnless { it.isAnyLocalAddress || it.isLoopbackAddress }
    }
} catch (_: SocketException) {
    null
}

// Docker's and Podman's marks in a container's root
private val CONTAINER_MARKERS = listOf("/.dockerenv", "/run/.containerenv")

private val ROUTE_PROBE = byteArrayOf(192.toByte(), 0, 2, 1)
private const val ROUTE_PROBE_PORT = 9
