package me.zhanghai.android.libarchive

import app.katari.core.archive.ARCHIVE_EOF
import app.katari.core.archive.ARCHIVE_OK
import app.katari.core.archive.failure
import app.katari.core.archive.libarchive
import app.katari.core.archive.newArchive
import com.sun.jna.NativeLong
import com.sun.jna.Pointer
import com.sun.jna.ptr.PointerByReference
import java.nio.charset.Charset

/**
 * The library Katari's Android app reads archives with, whose classes extensions call without bundling them, over the
 * desktop app's own libarchive: what extensions use of it to unpack an archive's files. A handle is a pointer.
 */
object Archive {
    @JvmStatic
    fun readNew(): Long = Pointer.nativeValue(libarchive().newArchive())

    /** libarchive reads names in the desktop's own encoding, UTF-8 nearly everywhere; one it can't hold fails. */
    @JvmStatic
    fun setCharset(archive: Long, charset: ByteArray?) {
        if (charset == null || Charset.forName(charset.decodeToString()) != Charsets.UTF_8) {
            throw UnsupportedOperationException("Desktop reads the names in an archive as UTF-8")
        }
    }

    @JvmStatic
    fun readSupportFilterAll(archive: Long) = check(archive, libarchive().readSupportFilterAll(Pointer(archive)))

    @JvmStatic
    fun readSupportFormatAll(archive: Long) = check(archive, libarchive().readSupportFormatAll(Pointer(archive)))

    @JvmStatic
    fun readOpenFileName(archive: Long, fileName: ByteArray, blockSize: Long) = check(
        archive,
        libarchive().readOpenFilename(Pointer(archive), fileName.decodeToString(), NativeLong(blockSize)),
    )

    /** The entry's handle, valid until the next one's, or 0 at the end. */
    @JvmStatic
    fun readNextHeader(archive: Long): Long {
        val entry = PointerByReference()
        val result = libarchive().readNextHeader(Pointer(archive), entry)
        if (result == ARCHIVE_EOF) return 0
        check(archive, result)
        return Pointer.nativeValue(entry.value)
    }

    @JvmStatic
    fun readDataIntoFd(archive: Long, fd: Int) = check(archive, libarchive().readDataIntoFd(Pointer(archive), fd))

    @JvmStatic
    fun readFree(archive: Long) {
        val _ = libarchive().readFree(Pointer(archive))
    }

    // A warning fails too, as in the Android library: a damaged 7z file gives only that and cuts the data off
    private fun check(archive: Long, result: Int) {
        if (result != ARCHIVE_OK) throw libarchive().failure(Pointer(archive), result)
    }
}
