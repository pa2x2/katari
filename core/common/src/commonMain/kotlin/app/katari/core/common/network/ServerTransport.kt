package app.katari.core.common.network

import okhttp3.HttpUrl
import java.net.InetAddress

/**
 * Whether a server the person typed the address of may be sent to: over HTTPS anywhere, and over plain HTTP only on a
 * local network, where a home server often has no certificate and nobody on the internet reads what crosses it. Every
 * server Katari connects to by a typed address follows this one rule.
 */
val HttpUrl.isPrivateInTransit: Boolean
    get() = isHttps || isLocalNetworkHost(host)

/** Whether the server runs on this device, so it answers without any network. */
val HttpUrl.isOnThisDevice: Boolean
    get() = host == "localhost" || host.endsWith(".localhost") || literalAddress(host)?.isLoopbackAddress == true

/**
 * Hosts a home network names or addresses: private, loopback, link-local and unique local addresses, and the names
 * local resolvers answer for (single-label names, `.local`, `.lan`, `.home.arpa`, `.internal`). Names are judged by
 * their shape alone, never by resolving them, so typing an address never sends a query.
 */
fun isLocalNetworkHost(host: String): Boolean {
    val name = host.lowercase().trimEnd('.')
    literalAddress(name)?.let { address ->
        return address.isLoopbackAddress || address.isSiteLocalAddress || address.isLinkLocalAddress ||
            (address.address.size == IPV6_BYTES && address.address[0].toInt() and 0xFE == 0xFC)
    }
    return name == "localhost" || '.' !in name || LOCAL_SUFFIXES.any { name.endsWith(it) }
}

// An IP literal is parsed without a lookup; anything else isn't one.
private fun literalAddress(host: String): InetAddress? {
    val isLiteral = ':' in host || IPV4.matches(host)
    return if (isLiteral) runCatching { InetAddress.getByName(host) }.getOrNull() else null
}

private const val IPV6_BYTES = 16
private val IPV4 = Regex("""\d{1,3}(\.\d{1,3}){3}""")
private val LOCAL_SUFFIXES = listOf(".local", ".lan", ".home.arpa", ".internal", ".localhost")
