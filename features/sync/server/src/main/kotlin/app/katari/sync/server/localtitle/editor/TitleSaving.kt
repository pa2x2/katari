package app.katari.sync.server.localtitle.editor

import app.katari.core.common.chapter.ChapterNumberText
import app.katari.localtitle.details.LocalTitleDetails
import app.katari.localtitle.details.LocalTitleDetailsFile
import app.katari.localtitle.file.isChapterFile
import app.katari.sync.protocol.file.FileCategory
import app.katari.sync.records.localtitle.LocalFileContent
import app.katari.sync.records.localtitle.LocalFilePayload
import app.katari.sync.records.localtitle.LocalTitleId
import app.katari.sync.records.localtitle.LocalTitlePayload
import app.katari.sync.records.localtitle.LocalTitleRecords
import app.katari.sync.records.payload.SyncedFile
import app.katari.sync.server.file.FileTransfers
import app.katari.sync.server.file.StoredFile
import app.katari.sync.server.localtitle.LocalTitles
import app.katari.sync.server.localtitle.StoredChapters
import app.katari.sync.server.localtitle.StoredLocalTitle
import app.katari.sync.server.localtitle.TitleContent
import app.katari.sync.server.record.RecordEdits
import app.katari.sync.server.record.changedTo
import eu.kanade.tachiyomi.source.entry.EntryType
import kotlinx.serialization.Serializable
import tachiyomi.core.common.storage.StorageFileNames
import kotlin.io.path.fileSize
import kotlin.time.Clock

/** What the web page changes of a title. The files are uploaded by then. */
@Serializable
internal class TitleChanges(
    /** Of the title to change; null for a new one. */
    val key: String? = null,
    val type: EntryType,
    val details: LocalTitleDetails,
    val newFiles: List<NewFile> = emptyList(),
    val removedFiles: Set<String> = emptySet(),
    /** The content of the title's `details.json` as the page was opened with it, null when it had none. */
    val detailsBefore: String? = null,
    /** Whether to save over a `details.json` that a device changed since. */
    val overOthers: Boolean = false,
    /** Whose library the title joins or leaves; a device that isn't among them keeps it as it does now. */
    val library: List<LibraryChange> = emptyList(),
)

@Serializable
internal class NewFile(
    override val path: String,
    override val isPictureFolder: Boolean = false,
    override val sha256: String,
    /** Epoch milliseconds, which date a chapter that names no date of its own. */
    val modifiedAt: Long,
) : TitleContent

internal sealed interface SaveOutcome {
    data object Saved : SaveOutcome

    data object NoName : SaveOutcome

    data object NoChapters : SaveOutcome

    /** The account has a title of this name already, which devices keep in the same folder. */
    class SameName(val title: StoredLocalTitle) : SaveOutcome

    /** The server doesn't have these any more: it keeps files that no title has for a day. */
    class FilesGone(val paths: List<String>) : SaveOutcome

    /** The number of the chapter in this file isn't one. */
    class NotANumber(val path: String) : SaveOutcome

    data object ChangedByDevice : SaveOutcome

    data object StorageFull : SaveOutcome

    /** The title was deleted meanwhile. */
    data object TitleGone : SaveOutcome
}

/** Saves titles as the web page has them, as records like those a device makes of a title in its folder. */
class TitleSaving internal constructor(
    private val titles: LocalTitles,
    private val chapters: StoredChapters,
    private val files: FileTransfers,
    private val edits: RecordEdits,
    private val clock: Clock,
) {
    /** [name] is what the folder of a new title is named after. */
    internal fun save(
        accountId: Long,
        changes: TitleChanges,
        name: String? = changes.details.title,
    ): SaveOutcome {
        val before = changes.key?.let { titles.find(accountId, it) ?: return SaveOutcome.TitleGone }
        val id = before?.id
            ?: titleIdFor(changes.type, name?.takeIf(String::isNotBlank) ?: return SaveOutcome.NoName)
        if (before == null) titles.sharingFolder(accountId, id)?.let { return SaveOutcome.SameName(it) }
        if (changes.details.title?.isBlank() == true) return SaveOutcome.NoName
        val type = before?.type ?: changes.type
        val problem = filesProblem(accountId, id, changes) ?: detailsProblem(before, changes)
        if (problem != null) return problem

        val left = before?.files.orEmpty().filterNot { it.path in changes.removedFiles }.map(::KeptFile)
        val newPaths = changes.newFiles.mapTo(HashSet()) { it.path }
        val title = ArrangedTitle(
            name = id.folder,
            type = type,
            files = left.filterNot { it.path in newPaths || it.path == LocalTitleDetailsFile.NAME } + changes.newFiles,
            details = changes.details,
            added = emptySet(),
            before = before,
            insides = AccountChapters(accountId, chapters),
        )
        if (title.firstChapter == null) return SaveOutcome.NoChapters
        val found = (title.inside.details ?: LocalTitleDetails()).let { it.copy(title = it.title ?: id.folder) }
        val details = detailsToSave(changes.details, before?.details, found, title)
        val detailsFile = detailsFile(accountId, details, before) ?: return SaveOutcome.StorageFull
        write(accountId, id, changes, title, detailsFile.takeIf { before?.detailsFile != null || details != EMPTY })
        return SaveOutcome.Saved
    }

    private fun filesProblem(accountId: Long, id: LocalTitleId, changes: TitleChanges): SaveOutcome? {
        require(changes.newFiles.all { id.canHold(it.path) }) { "Not files of a title" }
        val missing = files.missing(changes.newFiles.map { StoredFile(accountId, FileCategory.LOCAL_TITLE, it.sha256) })
            .mapTo(HashSet()) { it.sha256 }
        if (missing.isEmpty()) return null
        return SaveOutcome.FilesGone(changes.newFiles.filter { it.sha256 in missing }.map { it.path })
    }

    private fun detailsProblem(before: StoredLocalTitle?, changes: TitleChanges): SaveOutcome? {
        if (before != null && !changes.overOthers && before.detailsFile?.file?.sha256 != changes.detailsBefore) {
            return SaveOutcome.ChangedByDevice
        }
        return changes.details.chapters
            ?.find { it.number != null && ChapterNumberText.normalize(it.number?.content) == null }
            ?.let { SaveOutcome.NotANumber(it.file) }
    }

    /** What [details] are as the title's `details.json`, the one it has where that says the same; null without room. */
    private fun detailsFile(accountId: Long, details: LocalTitleDetails, before: StoredLocalTitle?): LocalFileContent? {
        before?.detailsFile?.takeIf { before.details == details }?.let { return it }
        val text = LocalTitleDetailsFile.writeReadably(details)
        val bytes = text.encodeToByteArray()
        val file = files.keep(accountId, FileCategory.LOCAL_TITLE, bytes) ?: return null
        return LocalFileContent(SyncedFile(file.sha256, bytes.size.toLong()), modifiedAt = now(), text = text)
    }

    private fun write(
        accountId: Long,
        id: LocalTitleId,
        changes: TitleChanges,
        title: ArrangedTitle,
        details: LocalFileContent?,
    ) {
        val insides = AccountChapters(accountId, chapters)
        val contents = changes.newFiles.associate { file ->
            val inside = file.takeIf { it.isPictureFolder || isChapterFile(title.type, it.path) }
                ?.let { insides.chapterInside(title.type, it) }
            file.path to LocalFileContent(
                file = SyncedFile(file.sha256, sizeOf(accountId, file.sha256)),
                modifiedAt = file.modifiedAt,
                isPictureFolder = file.isPictureFolder,
                inside = inside?.toJson(),
            )
        } + listOfNotNull(details?.let { LocalTitleDetailsFile.NAME to it })
        val inside = title.inside
        edits.edit(accountId) {
            put(LocalTitleRecords.TITLE, LocalTitleRecords.titleKey(id), LocalTitleRecords::filesOf) { last, now ->
                LocalTitlePayload(
                    type = id.type,
                    folder = id.folder,
                    cover = last?.cover.changedTo(inside.cover, now),
                    inside = last?.inside.changedTo(inside.details?.let(LocalTitleDetailsFile::write), now),
                )
            }
            (changes.removedFiles - contents.keys).forEach {
                delete(LocalTitleRecords.FILE, LocalTitleRecords.fileKey(id, it))
            }
            contents.forEach { (path, content) ->
                put(LocalTitleRecords.FILE, LocalTitleRecords.fileKey(id, path), LocalTitleRecords::filesOf) {
                        last,
                        now,
                    ->
                    LocalFilePayload(id.type, id.folder, path, last?.content.changedTo(content, now))
                }
            }
            changes.library.forEach { change ->
                val held = title.before?.holdings?.get(change.deviceId)
                writeLibraryChange(id, change, isThere = held?.inLibrary == true)
            }
        }
    }

    private fun sizeOf(accountId: Long, sha256: String): Long =
        checkNotNull(files.download(accountId, FileCategory.LOCAL_TITLE, sha256)).fileSize()

    private fun now(): Long = clock.now().toEpochMilliseconds()

    /** A file the account has of the title already. */
    private class KeptFile(file: LocalFilePayload) : TitleContent {
        override val path = file.path
        override val isPictureFolder = file.content.value.isPictureFolder
        override val sha256 = file.content.value.file.sha256
    }

    private companion object {
        val EMPTY = LocalTitleDetails()
    }
}

/** The title called [name], in a folder whose name every device's storage takes. */
internal fun titleIdFor(type: EntryType, name: String) = LocalTitleId(type, StorageFileNames.buildValidFilename(name))
