package eu.kanade.tachiyomi.data.backup.destination

import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.data.backup.storage.BackupWorkingFiles
import kotlinx.serialization.json.Json
import java.io.File

/**
 * Backups waiting for their destination, a folder per destination in the app's own files so they outlast a restart.
 * Each destination's delivery takes the newest and drops older ones, which a newer backup made pointless.
 *
 * A destination is "owed" a backup when automatic backups picked it but it wasn't ready for one yet; its delivery
 * makes its own once it is, so a waiting destination never gets a backup made while it wasn't ready.
 */
@Inject
class BackupOutbox(private val workingFiles: BackupWorkingFiles) {
    /**
     * A file to write a backup into, among the scratch files where a delivery never looks, which [put] then moves
     * into a destination's folder.
     */
    fun newFile(): File = File.createTempFile("backup", ".tachibk", workingFiles.scratchDirectory.toFile())

    /** Moves the backup in [file] into [destinationId]'s folder. */
    fun put(destinationId: String, file: File, details: OutgoingBackup.Details) {
        val name = "${details.createdAt}-${System.nanoTime()}"
        // Details first: a delivery that finds a backup without them drops it
        File(folder(destinationId), "$name$DETAILS").writeText(Json.encodeToString(details))
        val target = File(folder(destinationId), "$name$BACKUP")
        // The scratch and app folders can be on different file systems, which renaming doesn't cross
        if (!file.renameTo(target)) {
            val copy = File(folder(destinationId), "$name$COPYING")
            file.copyTo(copy, overwrite = true)
            copy.renameTo(target)
            file.delete()
        }
    }

    /** Puts a copy of [file] in the folder of every destination of [destinationIds]. */
    fun putCopies(destinationIds: Collection<String>, file: File, details: OutgoingBackup.Details) {
        destinationIds.forEach { id ->
            val copy = newFile()
            file.copyTo(copy, overwrite = true)
            put(id, copy, details)
        }
    }

    /** The newest backup waiting for [destinationId], after deleting older ones. */
    fun newest(destinationId: String): OutgoingBackup? {
        val waiting = folder(destinationId).listFiles { file -> file.name.endsWith(BACKUP) }.orEmpty()
            .sortedByDescending { it.name.substringBefore('-').toLongOrNull() ?: 0L }
        waiting.drop(1).forEach(::remove)
        val file = waiting.firstOrNull() ?: return null
        val details = runCatching { Json.decodeFromString<OutgoingBackup.Details>(detailsOf(file).readText()) }
            .getOrNull()
        if (details == null) {
            remove(file)
            return null
        }
        return OutgoingBackup(file, details)
    }

    fun remove(backup: OutgoingBackup) = remove(backup.file)

    fun clear(destinationId: String) {
        folder(destinationId).deleteRecursively()
    }

    fun isOwed(destinationId: String): Boolean = File(folder(destinationId), OWED).exists()

    fun setOwed(destinationId: String, owed: Boolean) {
        val marker = File(folder(destinationId), OWED)
        if (owed) marker.createNewFile() else marker.delete()
    }

    private fun remove(file: File) {
        detailsOf(file).delete()
        file.delete()
    }

    private fun detailsOf(file: File) = File(file.parentFile, file.name.removeSuffix(BACKUP) + DETAILS)

    private fun folder(destinationId: String): File =
        File(workingFiles.outboxDirectory.toFile(), destinationId).also { it.mkdirs() }

    private companion object {
        const val BACKUP = ".tachibk"
        const val DETAILS = ".json"
        const val COPYING = ".copying"
        const val OWED = "owed"
    }
}
