package tachiyomi.core.common.storage

import java.io.IOException

/**
 * Copies the file, or the folder with everything in it, into [folder] under the name [name]. Returns the copy, or null
 * where it failed, with nothing left of it.
 */
internal fun StorageFile.copyInto(folder: StorageFile, name: String): StorageFile? {
    val copy = (if (isDirectory) folder.createDirectory(name) else folder.createFile(name)) ?: return null
    return try {
        if (isDirectory) {
            val children = listFiles() ?: throw IOException("Can't list the folder $name")
            children.forEach { child ->
                val childName = child.name ?: throw IOException("A file in the folder $name has no name")
                child.copyInto(copy, childName) ?: throw IOException("Can't copy $childName")
            }
        } else {
            copy.openOutputStream().use { output -> openInputStream().use { it.copyTo(output) } }
        }
        copy
    } catch (_: IOException) {
        copy.delete()
        null
    }
}
