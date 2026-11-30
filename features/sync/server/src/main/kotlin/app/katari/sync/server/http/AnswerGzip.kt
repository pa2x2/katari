package app.katari.sync.server.http

import io.ktor.util.ContentEncoder
import io.ktor.util.GZipEncoder
import io.ktor.utils.io.ByteReadChannel
import io.ktor.utils.io.ByteWriteChannel
import io.ktor.utils.io.reader
import io.ktor.utils.io.toByteArray
import io.ktor.utils.io.writeFully
import io.ktor.utils.io.writer
import kotlinx.coroutines.DelicateCoroutinesApi
import kotlinx.coroutines.GlobalScope
import java.io.ByteArrayOutputStream
import java.util.zip.GZIPOutputStream
import kotlin.coroutines.CoroutineContext

/**
 * Gzip for the API's protobuf answers at a faster level than Ktor's own encoder, which compresses at zlib's default
 * (6). At that level gzip took about half the server's CPU for a device downloading a library; at [LEVEL] it takes
 * about half as long, for answers about 7% larger. The answers are already whole in memory, so they are compressed
 * in one go. Requests are decompressed as Ktor's encoder does.
 */
@OptIn(DelicateCoroutinesApi::class)
internal object AnswerGzip : ContentEncoder {
    private const val LEVEL = 3

    override val name: String = GZipEncoder.name

    override fun encode(source: ByteReadChannel, coroutineContext: CoroutineContext): ByteReadChannel =
        GlobalScope.writer(coroutineContext) { channel.writeFully(gzip(source.toByteArray())) }.channel

    override fun encode(source: ByteWriteChannel, coroutineContext: CoroutineContext): ByteWriteChannel =
        GlobalScope.reader(coroutineContext) { source.writeFully(gzip(channel.toByteArray())) }.channel

    override fun decode(source: ByteReadChannel, coroutineContext: CoroutineContext): ByteReadChannel =
        GZipEncoder.decode(source, coroutineContext)

    private fun gzip(bytes: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        object : GZIPOutputStream(out) {
            init {
                def.setLevel(LEVEL)
            }
        }.use { it.write(bytes) }
        return out.toByteArray()
    }
}
