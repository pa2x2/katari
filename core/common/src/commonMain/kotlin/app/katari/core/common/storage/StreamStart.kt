package app.katari.core.common.storage

import java.io.InputStream

/** The first [length] bytes, or all of them when there are fewer. `InputStream.readNBytes` needs Android 13. */
fun InputStream.readStart(length: Int): ByteArray {
    val start = ByteArray(length)
    var filled = 0
    while (filled < length) {
        val read = read(start, filled, length - filled)
        if (read == -1) break
        filled += read
    }
    return start.copyOf(filled)
}
