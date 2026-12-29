package tachiyomi.core.common.storage

import app.katari.core.common.platform.PlatformFacility
import java.io.File

@PlatformFacility
interface FolderProvider {

    fun directory(): File

    fun path(): String

    /** Where the app keeps its files on a device that can't show a folder picker, such as a TV; null on every other. */
    val ownFolder: OwnFolder? get() = null
}

/** A folder the app makes for itself, in place of one the user picks. */
fun interface OwnFolder {
    /** The folder's address, once it is there and this install can write in it; null while the storage lets it do neither. */
    fun make(): String?
}
