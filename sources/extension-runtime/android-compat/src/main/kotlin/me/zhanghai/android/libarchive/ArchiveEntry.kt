package me.zhanghai.android.libarchive

import app.katari.core.archive.libarchive
import com.sun.jna.Pointer

/** What [Archive] tells of an entry, by its handle. */
object ArchiveEntry {
    /** The `AE_IF*` bits of the entry's mode. */
    @JvmStatic
    fun filetype(entry: Long): Int = libarchive().entryFiletype(Pointer(entry))

    @JvmStatic
    fun pathnameUtf8(entry: Long): String? = libarchive().entryPathnameUtf8(Pointer(entry))?.getString(0, "UTF-8")

    @JvmStatic
    fun pathname(entry: Long): ByteArray? = libarchive().entryPathname(Pointer(entry))?.let { name ->
        name.getByteArray(0, name.indexOf(0, 0).toInt())
    }
}
