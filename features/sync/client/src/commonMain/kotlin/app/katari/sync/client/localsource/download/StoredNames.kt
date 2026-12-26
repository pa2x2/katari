package app.katari.sync.client.localsource.download

import tachiyomi.core.common.storage.StorageFile

/** What names on Android and on cards made for it can't hold, but those on other systems do. */
internal const val OFTEN_REFUSED_IN_NAMES = "\"*:<>?\\|"

/** Whether the storage can hold a file called [name] in this folder, found out before gigabytes came for nothing. */
internal fun StorageFile.takesName(name: String): Boolean {
    if (name.none { it in OFTEN_REFUSED_IN_NAMES }) return true
    val made = createFile(name)
    return (made != null && findFile(name) != null).also { made?.delete() }
}
