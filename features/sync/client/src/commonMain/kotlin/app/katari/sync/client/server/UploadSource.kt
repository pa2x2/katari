package app.katari.sync.client.server

import java.io.File
import java.io.InputStream

/** The bytes of a file to upload, which an upload that goes on reads from the middle. */
interface UploadSource {
    /** In bytes. */
    fun length(): Long

    fun open(): InputStream
}

fun File.asUploadSource(): UploadSource = object : UploadSource {
    override fun length() = this@asUploadSource.length()

    override fun open() = inputStream()
}
