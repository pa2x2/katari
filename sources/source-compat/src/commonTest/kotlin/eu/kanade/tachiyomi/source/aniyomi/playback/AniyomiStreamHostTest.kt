package eu.kanade.tachiyomi.source.aniyomi.playback

import app.katari.core.common.network.InProcessHosts
import eu.kanade.tachiyomi.animesource.model.MPVStreamable
import eu.kanade.tachiyomi.animesource.online.AnimeHttpSource
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import org.junit.jupiter.api.Test
import java.io.IOException
import java.nio.ByteBuffer

class AniyomiStreamHostTest {

    private val client = OkHttpClient.Builder().addInterceptor(InProcessHosts).build()

    private fun hostOf(contents: Map<String, String>): AniyomiStreamHost {
        val source = mockk<AnimeHttpSource> {
            every { createMPVStreamFactory() } returns { uri -> TextStream(contents[uri]) }
        }
        return AniyomiStreamHost(source)
    }

    private fun get(url: String, range: String? = null): Response = client.newCall(
        Request.Builder().url(url).apply { range?.let { header("Range", it) } }.build(),
    ).execute()

    @Test
    fun `every kind of link in a playlist leads back to the extension's stream`() {
        val host = hostOf(
            mapOf(
                "okhttp://kps3@cdn.example/show/index.m3u8?t=1" to """
                    #EXTM3U
                    #EXT-X-KEY:METHOD=AES-128,URI="okhttp://kps3@keys.example:8443/key?id=1"
                    relative.ts?n=1
                    /root.ts
                    https://plain.example/segment.ts
                """.trimIndent(),
                "okhttp://kps3@keys.example:8443/key?id=1" to "key",
                "okhttp://kps3@cdn.example/show/relative.ts?n=1" to "relative",
                "okhttp://kps3@cdn.example/root.ts" to "root",
            ),
        )
        val playlistUrl = host.link("okhttp://kps3@cdn.example/show/index.m3u8?t=1")

        val lines = get(playlistUrl).use { it.body.string() }.lines()
        val links = listOf(lines[1].substringAfter("URI=\"").removeSuffix("\""), lines[2], lines[3])

        links.map { get(playlistUrl.toHttpUrl().resolve(it).toString()).use { response -> response.body.string() } }
            .shouldContainExactly("key", "relative", "root")
        lines[4] shouldBe "https://plain.example/segment.ts"
    }

    // Read as a failure rather than the end, a range past the end makes the player report media it lost
    @Test
    fun `a range is answered as a server would, also past the end where the extension only fails`() {
        val host = hostOf(mapOf("okhttp://cdn.example/video.mp4" to "0123456789"))
        val url = host.link("okhttp://cdn.example/video.mp4")

        get(url, "bytes=4-6").use {
            it.code shouldBe 206
            it.header("Content-Range") shouldBe "bytes 4-6/10"
            it.body.string() shouldBe "456"
        }
        get(url, "bytes=10-").use { it.code shouldBe 416 }
    }

    /** Fails as an extension's stream does when its host refuses what is asked for. */
    private class TextStream(private val text: String?) : MPVStreamable {
        private var position = 0

        private val content by lazy {
            if (text == null || (position > 0 && position >= text.length)) throw IOException("The host refused it")
            text
        }

        override fun read(buffer: ByteBuffer): Int {
            val next = content.drop(position).take(buffer.remaining())
            buffer.put(next.encodeToByteArray())
            position += next.length
            return next.length
        }

        override fun seek(position: Long): Long = position.also { this.position = it.toInt() }

        override fun size(): Long = content.length.toLong()

        override fun cancel() = Unit

        override fun close() = Unit
    }
}
