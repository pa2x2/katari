package tachiyomi.core.common.storage

import okio.buffer
import java.io.InputStream
import java.io.OutputStream

// For the shared code that still reads and writes the JVM's streams

fun StorageFile.openInputStream(): InputStream = source().buffer().inputStream()

/** Like [StorageFile.sink]. Hands on what is written in blocks, so the file has all of it once the stream is closed. */
fun StorageFile.openOutputStream(append: Boolean = false): OutputStream = sink(append).buffer().outputStream()
