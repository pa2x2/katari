package app.katari.sync.server.localtitle.importing

import app.katari.localtitle.chapter.PictureFolder
import app.katari.localtitle.details.LocalTitleDetails
import app.katari.sync.protocol.file.FileCategory
import app.katari.sync.server.file.FileTransfers
import app.katari.sync.server.localtitle.LocalTitles
import app.katari.sync.server.localtitle.StoredLocalTitle
import app.katari.sync.server.localtitle.editor.DraftFile
import app.katari.sync.server.localtitle.editor.LibraryChange
import app.katari.sync.server.localtitle.editor.NewFile
import app.katari.sync.server.localtitle.editor.SaveOutcome
import app.katari.sync.server.localtitle.editor.TitleArranging
import app.katari.sync.server.localtitle.editor.TitleChanges
import app.katari.sync.server.localtitle.editor.TitleDraft
import app.katari.sync.server.localtitle.editor.TitleSaving
import app.katari.sync.server.localtitle.editor.draftFiles
import org.slf4j.LoggerFactory
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.nio.file.Path
import kotlin.io.path.inputStream

/** Why a title wasn't imported. */
internal sealed interface ImportProblem {
    /** It doesn't fit in what the account can store. */
    data object StorageFull : ImportProblem

    /** It doesn't fit on the server's disk, which has [free] bytes left. */
    class DiskFull(val free: Long) : ImportProblem

    /** Its folder is gone, or can't be read any more. */
    data object Unreadable : ImportProblem

    /** Anything else, which the log tells. */
    data object Other : ImportProblem
}

/** Copies the files of a folder into an account, and makes the title of them, or adds them to the one it has. */
class TitleImporting internal constructor(
    private val titles: LocalTitles,
    private val files: FileTransfers,
    private val arranging: TitleArranging,
    private val saving: TitleSaving,
) {
    /**
     * Imports [title] from a folder called [name]; null once that is done. [onCopied] hears of each piece that was
     * copied, and stops all of it by throwing. Nothing is the account's until every file is copied, so a title that
     * can't be imported leaves nothing there.
     */
    internal fun import(
        accountId: Long,
        name: String,
        title: FolderContent.Title,
        library: List<LibraryChange>,
        onCopied: (Long) -> Unit,
    ): ImportProblem? {
        val size = title.size
        if (!files.hasRoomFor(accountId, size)) return ImportProblem.StorageFull
        files.freeSpace().let { free -> if (free < size) return ImportProblem.DiskFull(free) }
        val prepared = ArrayList<FileTransfers.PreparedFile>()
        try {
            title.newFiles.forEach { file -> prepared += files.prepare { file.copyTo(it, onCopied) } }
            val kept = title.newFiles.zip(prepared) { file, copy ->
                val stored = copy.keep(accountId, FileCategory.LOCAL_TITLE) ?: return ImportProblem.StorageFull
                NewFile(file.path, file.isPictureFolder, stored.sha256, file.modifiedAt)
            }
            return save(accountId, name, title, kept, library)
        } catch (e: UnreadableFile) {
            log.warn("Can't read what is to be imported", e)
            return ImportProblem.Unreadable
        } finally {
            prepared.forEach { it.close() }
        }
    }

    /**
     * Adds the files [kept] of [title] to what the account has of it now. Copying them can take hours, in which devices
     * or the page may have changed it, and reading new chapters long enough for that to happen again. Those are
     * remembered, so another try is quick.
     */
    private fun save(
        accountId: Long,
        name: String,
        title: FolderContent.Title,
        kept: List<NewFile>,
        library: List<LibraryChange>,
    ): ImportProblem? {
        repeat(SAVES_TRIED) {
            val before = titles.folders(accountId).sharing(title.id)
            if (before?.detailsProblem != null || (before == null && title.before != null)) return ImportProblem.Other
            val added = kept.filter { before?.file(it.path) == null }
            val changes = TitleChanges(
                key = before?.key,
                type = title.type,
                details = before?.let { detailsForMore(accountId, it) } ?: detailsOfNew(accountId, name, title, added),
                newFiles = added,
                writtenDetails = title.detailsText.takeIf { before == null },
                detailsBefore = before?.detailsFile?.file?.sha256,
                library = library,
            )
            when (val outcome = saving.save(accountId, changes, name)) {
                is SaveOutcome.Saved -> return null
                SaveOutcome.StorageFull -> return ImportProblem.StorageFull
                SaveOutcome.ChangedMeanwhile, is SaveOutcome.SameName, SaveOutcome.TitleGone -> {}
                else -> {
                    log.warn("Can't save an imported title: {}", outcome::class.simpleName)
                    return ImportProblem.Other
                }
            }
        }
        log.warn("Can't save an imported title, which keeps changing")
        return ImportProblem.Other
    }

    /** The title is called as its files or its folder are where its `details.json` doesn't say. */
    private fun detailsOfNew(
        accountId: Long,
        name: String,
        title: FolderContent.Title,
        kept: List<NewFile>,
    ): LocalTitleDetails {
        val details = title.details ?: LocalTitleDetails()
        if (details.title != null) return details
        val draft = TitleDraft(type = title.type, files = kept.map(::drafted), details = details)
        return details.copy(title = arranging.arrange(accountId, draft).found.title ?: name)
    }

    /** What the title says already, for files that are added to it to be shown beside the chapters it lists. */
    private fun detailsForMore(accountId: Long, title: StoredLocalTitle): LocalTitleDetails {
        val details = title.details ?: LocalTitleDetails()
        val draft = TitleDraft(key = title.key, files = title.draftFiles(), details = details)
        return details.copy(leftOut = arranging.arrange(accountId, draft).leftOut)
    }

    private fun drafted(file: NewFile) = DraftFile(file.path, file.isPictureFolder, file.sha256)

    private fun ImportFile.copyTo(output: OutputStream, onCopied: (Long) -> Unit) {
        if (isPictureFolder) {
            val pictures = files.map { picture ->
                PictureFolder.PackedFile(picture.path.substringAfterLast('/')) { FolderInput(picture.source, onCopied) }
            }
            PictureFolder.pack(pictures, output)
        } else {
            FolderInput(files.single().source, onCopied).use { it.copyTo(output, BUFFER_BYTES) }
        }
    }

    private companion object {
        const val BUFFER_BYTES = 1024 * 1024
        const val SAVES_TRIED = 10
        val log = LoggerFactory.getLogger(TitleImporting::class.java)
    }
}

private class UnreadableFile(cause: IOException) : IOException(cause)

/** Reads [file], telling [onRead] of each piece. What goes wrong with it is an [UnreadableFile]. */
private class FolderInput(file: Path, private val onRead: (Long) -> Unit) : InputStream() {
    private val input = reading { file.inputStream() }

    override fun read(): Int = reading(input::read).also { if (it >= 0) onRead(1) }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int =
        reading { input.read(buffer, offset, length) }.also { if (it > 0) onRead(it.toLong()) }

    override fun close() = input.close()

    private inline fun <T> reading(read: () -> T): T = try {
        read()
    } catch (e: IOException) {
        throw UnreadableFile(e)
    }
}
