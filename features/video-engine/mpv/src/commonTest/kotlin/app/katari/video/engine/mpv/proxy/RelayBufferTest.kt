package app.katari.video.engine.mpv.proxy

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import java.io.IOException
import java.io.OutputStream
import java.util.concurrent.CompletableFuture
import java.util.concurrent.CountDownLatch
import java.util.concurrent.ExecutionException
import java.util.concurrent.TimeUnit

class RelayBufferTest {

    @Test
    fun `mpv going while the host's side waits for room ends the read instead of leaving it waiting`() {
        val writing = CountDownLatch(1)
        val mpvGone = IOException("Broken pipe")
        val output = MpvConnectionOutput(
            object : OutputStream() {
                override fun write(b: Int) = Unit

                override fun write(b: ByteArray, off: Int, len: Int) {
                    writing.await()
                    throw mpvGone
                }
            },
        )
        val buffer = RelayBuffer(capacity = 1)
        val body = RelayedBody(HeaderSet.Stream, "segment.ts", expected = 3L * CHUNK)
        // Past MpvConnectionOutput's own buffer, so each write reaches mpv's side.
        val chunk = ByteArray(CHUNK)
        val drain = CompletableFuture.runAsync { buffer.drainTo(output, body) }

        buffer.put(chunk, CHUNK)
        val read = CompletableFuture.runAsync {
            buffer.put(chunk, CHUNK)
            buffer.put(chunk, CHUNK)
        }
        while (!buffer.waitedForRoom) Thread.onSpinWait()
        writing.countDown()

        val failure = shouldThrow<ExecutionException> { read.get(5, TimeUnit.SECONDS) }
        failure.cause shouldBe mpvGone
        drain.get(5, TimeUnit.SECONDS)
        shouldThrow<IOException> { buffer.awaitDrained() } shouldBe mpvGone
    }

    private companion object {
        const val CHUNK = 16 * 1024
    }
}
