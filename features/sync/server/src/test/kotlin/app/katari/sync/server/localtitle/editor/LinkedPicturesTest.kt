package app.katari.sync.server.localtitle.editor

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import java.net.InetAddress

class LinkedPicturesTest {

    @Test
    fun `no address of the server's own network counts as the internet however it is written`() {
        val own = listOf(
            "127.0.0.1", "0.0.0.0", "10.0.0.3", "172.17.0.1", "192.168.1.1", "169.254.169.254", "100.100.1.1",
            "224.0.0.1", "255.255.255.255", "::1", "::", "fe80::1", "fd12:3456::1", "::ffff:192.168.1.1",
            "::192.168.1.1", "64:ff9b::c0a8:101", "2002:c0a8:101::1", "2001:0:c0a8:101::1",
        )
        val others = listOf("1.1.1.1", "172.32.0.1", "192.0.78.9", "2606:4700:4700::1111", "2001:4860:4860::8888")

        (own + others).filter { InetAddress.getByName(it).isOnInternet } shouldBe others
    }
}
