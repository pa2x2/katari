package app.katari.entry.interactions.manga.enhancement.artifact

import app.katari.enhancement.api.result.KeptEnhancedImages
import tachiyomi.core.common.storage.StorageFile
import tachiyomi.core.common.storage.openInputStream
import tachiyomi.core.common.storage.openOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream

/**
 * Enhanced images kept as files in [folder], which is listed once: a document folder costs a query per lookup, and
 * every band of a page opens its file again.
 */
internal class StorageFolderKeptImages(private val folder: StorageFile) : KeptEnhancedImages {
    private val files by lazy {
        folder.listFiles().orEmpty().mapNotNull { file -> file.name?.let { it to file } }.toMap(HashMap())
    }

    override fun open(name: String): InputStream? =
        synchronized(this) { files[name] }?.takeIf { it.isFile }?.openInputStream()

    override fun write(name: String, write: (OutputStream) -> Unit) {
        val temporaryName = "$name.tmp"
        synchronized(this) { files.remove(temporaryName) }?.delete()
        val temporary = folder.createFile(temporaryName) ?: throw IOException("Could not create $temporaryName")
        try {
            temporary.openOutputStream().buffered().use(write)
            synchronized(this) { files.remove(name) }?.delete()
            val written = temporary.renameTo(name) ?: throw IOException("Could not rename $temporaryName")
            synchronized(this) { files[name] = written }
        } catch (error: Throwable) {
            temporary.delete()
            throw error
        }
    }
}
