package app.katari.webview.jcef.page.extension

import java.io.InputStream
import java.io.SequenceInputStream

/** The UTF-8 [text] with one byte order mark at its start, whether or not it came with one. */
internal class Utf8MarkedStream(private val text: InputStream) : InputStream() {
    // Its first bytes may be waited for, so they are only read once something reads this
    private val marked by lazy {
        val start = text.readNBytes(MARK.size)
        val rest = if (start.contentEquals(MARK)) text else SequenceInputStream(start.inputStream(), text)
        SequenceInputStream(MARK.inputStream(), rest)
    }

    override fun read(): Int = marked.read()

    override fun read(bytes: ByteArray, offset: Int, length: Int): Int = marked.read(bytes, offset, length)

    override fun close() = text.close()

    private companion object {
        val MARK = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte())
    }
}
