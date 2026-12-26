package app.katari.sync.client.server

import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream

/** Where the bytes of a download go; one that was cut off goes on after those it has. */
interface DownloadTarget {
    /** In bytes, what came so far. */
    fun length(): Long

    /** Takes what follows that, or everything anew unless [append]. */
    fun open(append: Boolean): OutputStream
}

fun File.asDownloadTarget(): DownloadTarget = object : DownloadTarget {
    override fun length() = this@asDownloadTarget.length()

    override fun open(append: Boolean) = FileOutputStream(this@asDownloadTarget, append)
}
