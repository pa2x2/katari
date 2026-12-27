package app.katari.sync.server.localtitle.editor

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
    /** The text of a `details.json` that came with the files and says [details], whose notes stay. */
    val writtenDetails: String? = null,
    /** The content of the title's `details.json` as the page was opened with it, null when it had none. */
    val detailsBefore: String? = null,
    /** The content of each file the title had then, by where it lies. */
    val filesBefore: Map<String, String> = emptyMap(),
    /** Whether to save over what a device or another page changed since. */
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
    /** [detailsFile] is the content of the title's `details.json` now, null without one. */
    class Saved(val key: String, val detailsFile: String?) : SaveOutcome

    data object NoName : SaveOutcome

    data object NoChapters : SaveOutcome

    /** The account has a title of this name already, which devices keep in the same folder. */
    class SameName(val title: StoredLocalTitle) : SaveOutcome

    /** The server doesn't have these any more: it keeps files that no title has for a day. */
    class FilesGone(val paths: List<String>) : SaveOutcome

    /** The number of the chapter in this file isn't one. */
    class NotANumber(val path: String) : SaveOutcome

    /** A device or another page changed what this would write over. */
    data object ChangedMeanwhile : SaveOutcome

    /** A newer app wrote some of the title, which this server can't read. */
    data object MadeByNewerApp : SaveOutcome

    data object StorageFull : SaveOutcome

    /** Its `details.json` can't be read, and nobody was told that this would replace it. */
    data object UnreadableDetails : SaveOutcome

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
        if (changes.details.title?.isBlank() == true) return SaveOutcome.NoName
        val type = before?.type ?: changes.type
        val problem = titleProblem(accountId, id, before, changes)
            ?: filesProblem(accountId, id, changes)
            ?: changes.details.chapterWithWrongNumber()?.let { SaveOutcome.NotANumber(it.file) }
        if (problem != null) return problem

        val left = before?.draftFiles().orEmpty().filterNot { it.path in changes.removedFiles }
        val newPaths = changes.newFiles.mapTo(HashSet()) { it.path }
        // The page lists what has gone since as if it were still there
        val gone = changes.filesBefore.keys - left.mapTo(HashSet()) { it.path } - newPaths
        val title = ArrangedTitle(
            name = id.folder,
            type = type,
            files = left.filterNot { it.path in newPaths || it.path == LocalTitleDetailsFile.NAME } + changes.newFiles,
            details = changes.details.without(gone),
            before = before,
            insides = AccountChapters(accountId, chapters),
        )
        if (title.firstChapter == null) return SaveOutcome.NoChapters
        val found = (title.inside.details ?: LocalTitleDetails()).let { it.copy(title = it.title ?: id.folder) }
        val details = detailsToSave(title.details.withSingleChapterOf(title), before?.details, found, title)
        val detailsFile =
            detailsFile(accountId, details, before, changes.writtenDetails) ?: return SaveOutcome.StorageFull
        return write(
            accountId,
            id,
            changes,
            title,
            detailsFile.takeIf { before?.detailsFile != null || details != EMPTY },
        )
    }

    /** Why the title isn't to be written over [now], what the account has of it, null for nothing. */
    private fun titleProblem(
        accountId: Long,
        id: LocalTitleId,
        now: StoredLocalTitle?,
        changes: TitleChanges,
    ): SaveOutcome? = when {
        changes.key == null -> titles.folders(accountId).sharing(id)?.let { SaveOutcome.SameName(it) }
        now == null -> SaveOutcome.TitleGone
        now.isOfNewerApp -> SaveOutcome.MadeByNewerApp
        changes.overOthers -> null
        now.detailsFile?.file?.sha256 != changes.detailsBefore || changes.writesOverOthers(now) ->
            SaveOutcome.ChangedMeanwhile
        else -> null
    }

    /** Whether a file these replace or remove is another one in [now] than the page knew. */
    private fun TitleChanges.writesOverOthers(now: StoredLocalTitle): Boolean {
        val contents = now.files.associate { it.path to it.content.value.file.sha256 }
        fun isAnother(path: String) = contents[path].let { it != null && it != filesBefore[path] }
        return newFiles.any { isAnother(it.path) && contents[it.path] != it.sha256 } || removedFiles.any(::isAnother)
    }

    private fun filesProblem(accountId: Long, id: LocalTitleId, changes: TitleChanges): SaveOutcome? {
        require(changes.newFiles.all { id.canHold(it.path) }) { "Not files of a title" }
        val missing = files.missing(changes.newFiles.map { StoredFile(accountId, FileCategory.LOCAL_TITLE, it.sha256) })
            .mapTo(HashSet()) { it.sha256 }
        if (missing.isEmpty()) return null
        return SaveOutcome.FilesGone(changes.newFiles.filter { it.sha256 in missing }.map { it.path })
    }

    /**
     * What [details] are as the title's `details.json`, the one it has where that says the same and none was [written]
     * in its place; null without room.
     */
    private fun detailsFile(
        accountId: Long,
        details: LocalTitleDetails,
        before: StoredLocalTitle?,
        written: String?,
    ): LocalFileContent? {
        before?.detailsFile?.takeIf { before.details == details && written == null }?.let { return it }
        val text = LocalTitleDetailsFile.writeReadably(details, before = written ?: before?.detailsFile?.text)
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
    ): SaveOutcome {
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
        var outcome: SaveOutcome = SaveOutcome.Saved(LocalTitleRecords.titleKey(id), details?.file?.sha256)
        edits.edit(accountId) {
            // Reading the new chapters took a while
            val now = changes.key?.let { titles.find(accountId, it) }
            titleProblem(accountId, id, now, changes)?.let {
                outcome = it
                return@edit
            }
            put(LocalTitleRecords.TITLE, LocalTitleRecords.titleKey(id), LocalTitleRecords::filesOf) { last, now ->
                LocalTitlePayload(
                    type = id.type,
                    folder = id.folder,
                    cover = last?.cover.changedTo(title.inside.cover, now),
                    inside = last?.inside.changedTo(title.insideText, now),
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
        return outcome
    }

    private fun sizeOf(accountId: Long, sha256: String): Long =
        checkNotNull(files.download(accountId, FileCategory.LOCAL_TITLE, sha256)).fileSize()

    private fun now(): Long = clock.now().toEpochMilliseconds()

    private companion object {
        val EMPTY = LocalTitleDetails()
    }
}

/** These without what they say of the files at [paths]. */
private fun LocalTitleDetails.without(paths: Set<String>): LocalTitleDetails {
    if (paths.isEmpty()) return this
    fun List<LocalTitleDetails.Track>?.left() = this?.filterNot { it.file in paths }
    return copy(
        cover = cover?.takeUnless { it in paths },
        background = background?.takeUnless { it in paths },
        leftOut = leftOut?.filterNot { it in paths },
        chapters = chapters?.filterNot { it.file in paths }?.map { chapter ->
            chapter.copy(
                preview = chapter.preview?.takeUnless { it in paths },
                subtitles = chapter.subtitles.left(),
                audio = chapter.audio.left(),
            )
        },
    )
}

/** A new title in one file opens straight away, until it has more of them. */
private fun LocalTitleDetails.withSingleChapterOf(title: ArrangedTitle): LocalTitleDetails {
    val before = title.before
    return when {
        before == null && singleChapter == null -> copy(singleChapter = title.chapterCount == 1)
        before?.chapterCount == 1 && title.chapterCount > 1 -> copy(singleChapter = false)
        else -> this
    }
}

/** The title called [name], in a folder whose name every device's storage takes. */
internal fun titleIdFor(type: EntryType, name: String) = LocalTitleId(type, StorageFileNames.buildValidFilename(name))
