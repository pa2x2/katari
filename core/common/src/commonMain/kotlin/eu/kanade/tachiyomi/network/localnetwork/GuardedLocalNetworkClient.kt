package eu.kanade.tachiyomi.network.localnetwork

import app.katari.core.common.network.localnetwork.LocalNetworkPermission
import okhttp3.Dns
import okhttp3.OkHttpClient
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.net.SocketAddress
import javax.net.SocketFactory

/**
 * Fails connections to the local network fast while [permission] is withheld, and asks for it. Without this, blocked TCP
 * connections only surface as a connect timeout.
 *
 * Checks happen when a socket connects, which covers IP literals that bypass [Dns], and when a multicast DNS name is
 * resolved, which fails before any socket exists.
 *
 * [deniedMessage] words the [LocalNetworkAccessDeniedException] for a host in the user's language.
 */
fun OkHttpClient.guardedBy(
    permission: LocalNetworkPermission,
    deniedMessage: (host: String) -> String,
): OkHttpClient {
    require(socketFactory === SocketFactory.getDefault()) { "The local network guard replaces the socket factory" }
    val guard = LocalNetworkGuard(permission, deniedMessage)
    return newBuilder()
        .socketFactory(guard.GuardedSocketFactory())
        .dns(guard.GuardedDns(dns))
        .build()
}

private class LocalNetworkGuard(
    private val permission: LocalNetworkPermission,
    private val deniedMessage: (host: String) -> String,
) {

    fun checkHost(host: String) {
        if (permission.isGranted) return
        permission.request()
        throw LocalNetworkAccessDeniedException(deniedMessage(host))
    }

    inner class GuardedDns(private val delegate: Dns) : Dns {
        override fun lookup(hostname: String): List<InetAddress> {
            if (isMulticastDnsHostName(hostname)) checkHost(hostname)
            return delegate.lookup(hostname)
        }
    }

    inner class GuardedSocketFactory : SocketFactory() {
        override fun createSocket(): Socket = GuardedSocket()

        override fun createSocket(host: String, port: Int): Socket {
            return GuardedSocket().apply { connect(InetSocketAddress(host, port)) }
        }

        override fun createSocket(host: String, port: Int, localHost: InetAddress, localPort: Int): Socket {
            return GuardedSocket().apply {
                bind(InetSocketAddress(localHost, localPort))
                connect(InetSocketAddress(host, port))
            }
        }

        override fun createSocket(host: InetAddress, port: Int): Socket {
            return GuardedSocket().apply { connect(InetSocketAddress(host, port)) }
        }

        override fun createSocket(address: InetAddress, port: Int, localAddress: InetAddress, localPort: Int): Socket {
            return GuardedSocket().apply {
                bind(InetSocketAddress(localAddress, localPort))
                connect(InetSocketAddress(address, port))
            }
        }
    }

    private inner class GuardedSocket : Socket() {
        override fun connect(endpoint: SocketAddress, timeout: Int) {
            if (endpoint is InetSocketAddress && endpoint.address?.isLocalNetworkAddress() == true) {
                checkHost(endpoint.hostString)
            }
            super.connect(endpoint, timeout)
        }
    }
}
