package app.katari.core.archive

import app.katari.core.common.nativelibrary.loadNativeLibrary
import com.sun.jna.FunctionMapper
import com.sun.jna.Library
import com.sun.jna.Memory
import com.sun.jna.NativeLong
import com.sun.jna.Pointer
import com.sun.jna.ptr.PointerByReference
import java.io.IOException

/**
 * The part of libarchive (`archive.h`, `archive_entry.h`) the app and its extensions call. Each function is the C one
 * with the `archive_` prefix and in snake case: [readNextHeader] is `archive_read_next_header`.
 */
interface Libarchive : Library {
    fun readNew(): Pointer?

    fun readSupportFilterAll(archive: Pointer): Int

    fun readSupportFormatAll(archive: Pointer): Int

    fun readOpenFilename(archive: Pointer, fileName: String, blockSize: NativeLong): Int

    fun readNextHeader(archive: Pointer, entry: PointerByReference): Int

    /** The number of bytes read into [buffer], 0 at the end of the entry, negative on an error. */
    fun readData(archive: Pointer, buffer: Memory, size: NativeLong): NativeLong

    /** Writes the rest of the entry's data to the file behind [descriptor]. */
    fun readDataIntoFd(archive: Pointer, descriptor: Int): Int

    fun readFree(archive: Pointer): Int

    fun errorString(archive: Pointer): String?

    fun entryPathnameUtf8(entry: Pointer): Pointer?

    fun entryPathname(entry: Pointer): Pointer?

    /** The `AE_IF*` bits of the entry's mode. */
    fun entryFiletype(entry: Pointer): Int
}

const val ARCHIVE_EOF = 1
const val ARCHIVE_OK = 0

/** Results below it are failures; libarchive's own examples carry on after it and the results above it. */
internal const val ARCHIVE_WARN = -20

internal const val AE_IFREG = 0x8000

/**
 * libarchive, loaded on first use: the copy the app carries for its system, which has its compression libraries
 * built in so that the system's archive libraries never matter, or else the system's own.
 * Throws [LibarchiveUnavailableException] when neither loads; that is decided once per run, so installing libarchive
 * takes effect after a restart.
 */
fun libarchive(): Libarchive = loadedLibarchive.getOrElse { throw LibarchiveUnavailableException(it) }

fun Libarchive.newArchive(): Pointer = readNew() ?: throw IOException("libarchive couldn't allocate an archive")

/** What went wrong with [archive] in the call that gave [result]. */
fun Libarchive.failure(archive: Pointer, result: Number): IOException =
    IOException(errorString(archive) ?: "libarchive error $result")

private val loadedLibarchive: Result<Libarchive> by lazy {
    loadNativeLibrary("archive", Libarchive::class.java, LIBRARY_OPTIONS)
}

private val LIBRARY_OPTIONS = mapOf(
    Library.OPTION_FUNCTION_MAPPER to FunctionMapper { _, method -> "archive_" + method.name.toSnakeCase() },
)

private fun String.toSnakeCase(): String = buildString {
    for (char in this@toSnakeCase) {
        if (char.isUpperCase()) append('_').append(char.lowercaseChar()) else append(char)
    }
}
