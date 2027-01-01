package tachiyomi.core.common.storage

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import com.hippo.unifile.UniFile
import eu.kanade.tachiyomi.util.storage.DiskUtil
import okio.Sink
import okio.Source
import okio.sink
import okio.source
import java.io.File
import java.io.FileOutputStream

/**
 * A storage file over UniFile. [context] lets [listWithDetails] read a document folder in one provider query; files
 * made without one list file by file. The files this one finds, makes and lists carry it on.
 */
class UniFileStorageFile(val file: UniFile, private val context: Context? = null) : StorageFile {
    override val name: String?
        get() = file.name

    override val uri: String
        get() = file.uri.toString()

    override val displayablePath: String
        get() = file.filePath ?: uri

    override val isDirectory: Boolean
        get() = file.isDirectory

    override val isFile: Boolean
        get() = file.isFile

    override fun exists(): Boolean = file.exists()

    override fun canWrite(): Boolean = file.canWrite()

    override fun length(): Long = file.length()

    override fun lastModified(): Long = file.lastModified()

    override fun listFiles(): List<StorageFile>? = file.listFiles()?.map(::child)

    override fun listWithDetails(): List<ListedStorageFile> =
        DirectoryListing(context).list(file).map { listed ->
            ListedStorageFile(
                file = child(listed.file),
                name = listed.name,
                isDirectory = listed.isDirectory,
                length = listed.length,
                lastModified = listed.lastModified,
            )
        }

    override fun findFile(name: String): StorageFile? = file.findFile(name)?.let(::child)

    override fun createFile(name: String): StorageFile? = file.createFile(name)?.let(::child)

    override fun createDirectory(name: String): StorageFile? = file.createDirectory(name)?.let(::child)

    // UniFile renames the file in place, so this wrapper names the renamed file too.
    override fun renameTo(name: String): StorageFile? = takeIf { file.renameTo(name) }

    override fun moveTo(folder: StorageFile, name: String): StorageFile? {
        if (folder.findFile(name) != null) return null
        return moveInPlace(folder, name) ?: copyInto(folder, name)?.also { delete() }
    }

    /** Moves the file without rewriting it, or returns null where the storage can't, as not every provider does. */
    private fun moveInPlace(folder: StorageFile, name: String): StorageFile? {
        val target = folder.toUniFile()
        if (file.uri.scheme == ContentResolver.SCHEME_FILE && target.uri.scheme == ContentResolver.SCHEME_FILE) {
            val moved = File(checkNotNull(target.filePath), name)
            return if (File(checkNotNull(file.filePath)).renameTo(moved)) folder.findFile(name) else null
        }
        val resolver = context?.contentResolver ?: return null
        val parent = file.parentFile?.uri ?: return null
        val formerName = file.name ?: return null
        // A move keeps the name, so a file that has it in the target folder would be in the way
        if (formerName != name && folder.findFile(formerName) != null) return null
        val movedUri = resolver.moveDocument(file.uri, parent, target.uri) ?: return null
        val moved = folder.findFile(formerName)
        if (formerName == name) return moved
        return moved?.renameTo(name) ?: run {
            val _ = resolver.moveDocument(movedUri, target.uri, parent)
            null
        }
    }

    private fun ContentResolver.moveDocument(document: Uri, from: Uri, to: Uri): Uri? = try {
        DocumentsContract.moveDocument(this, document, from, to)
    } catch (_: Exception) {
        // Providers throw what they like for a move they don't support
        null
    }

    override fun delete(): Boolean = file.delete()

    override fun availableBytes(): Long = DiskUtil.getAvailableStorageSpace(file)

    override fun source(): Source = file.openInputStream().source()

    // Some document providers open a document for writing without emptying it, which would leave the end of a longer
    // old content behind what is written.
    override fun sink(append: Boolean): Sink {
        val output = file.openOutputStream(append)
        if (!append) (output as? FileOutputStream)?.channel?.truncate(0)
        return output.sink()
    }

    private fun child(file: UniFile) = UniFileStorageFile(file, context)
}

/**
 * The UniFile behind a storage file, for the code that still reads UniFile (the readers and the downloads, until they
 * move onto [StorageFile]). Every storage file on Android is a [UniFileStorageFile].
 */
fun StorageFile.toUniFile(): UniFile = (this as UniFileStorageFile).file
