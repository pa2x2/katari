package app.katari.sync.client.file.local

import app.cash.sqldelight.async.coroutines.awaitAsList
import app.katari.core.platform.storage.AppPrivateDirectories
import app.katari.sync.client.record.LocalRef
import app.katari.sync.protocol.file.FileReference
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import tachiyomi.data.DatabaseHandler
import java.io.File

/**
 * Finds the bytes a record names among the files of this device. Besides those in place for an owner, these are copies
 * of files only this device had when their profile was taken off it ([keep]), which would otherwise be gone once the
 * profile comes back.
 */
@Inject
class HeldFiles(
    private val handler: DatabaseHandler,
    private val files: OwnedFiles,
    private val directories: AppPrivateDirectories,
) {
    /** A file here that holds [reference] now, checked by its content. */
    internal suspend fun OwnedFiles.Locked.find(reference: FileReference): File? =
        owners(reference).firstNotNullOfOrNull { owner -> file(owner)?.takeIf { it.holds(reference) } }
            ?: kept(reference).takeIf { it.exists() && it.holds(reference) }

    /** Lets go of a kept copy of [reference], which is in place again. */
    internal suspend fun forgetKept(reference: FileReference) {
        val _ = withContext(Dispatchers.IO) { kept(reference).delete() }
    }

    /** Copies [references] aside, before the owners that have them in place go. */
    internal suspend fun keep(references: Collection<FileReference>) = files.locked {
        references.forEach { reference ->
            val kept = kept(reference)
            val _ = find(reference)?.takeIf { it != kept }?.copyTo(kept, overwrite = true)
        }
    }

    internal suspend fun forgetKept() {
        val _ = withContext(Dispatchers.IO) { folder().deleteRecursively() }
    }

    /** The owners here whose file in place was [reference] when sync last looked. */
    internal suspend fun owners(reference: FileReference): List<FileOwner> =
        handler.await { sync_filesQueries.placedAs(reference.category.stored, reference.sha256).awaitAsList() }
            .map { FileOwner.of(reference.category, LocalRef(it.owner)) }

    private fun File.holds(reference: FileReference) = contentOf(this).sha256 == reference.sha256

    private fun kept(reference: FileReference) = File(folder(), "${reference.category.stored}-${reference.sha256}")

    private fun folder() = File(directories.files.toFile(), "sync-kept-files")
}
