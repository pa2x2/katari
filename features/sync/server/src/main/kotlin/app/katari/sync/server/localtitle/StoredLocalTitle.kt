package app.katari.sync.server.localtitle

import app.katari.localtitle.details.LocalTitleDetails
import app.katari.localtitle.details.LocalTitleDetailsFile
import app.katari.localtitle.details.TitlePicture
import app.katari.localtitle.details.UnreadableDetailsException
import app.katari.localtitle.file.TitleFilePath
import app.katari.sync.protocol.device.DeviceId
import app.katari.sync.records.localtitle.HeldFiles
import app.katari.sync.records.localtitle.HeldTitle
import app.katari.sync.records.localtitle.LibraryRequest
import app.katari.sync.records.localtitle.LocalFileContent
import app.katari.sync.records.localtitle.LocalFilePayload
import app.katari.sync.records.localtitle.LocalTitleId
import app.katari.sync.records.localtitle.LocalTitlePayload
import app.katari.sync.records.payload.SyncedFile
import eu.kanade.tachiyomi.source.entry.EntryType

/** A title of an account's local source as its records have it, which says what the apps show of it. */
class StoredLocalTitle(
    /** The key of the title's own record, by which the page's addresses name the title. */
    val key: String,
    val id: LocalTitleId,
    val type: EntryType,
    /** Null until the title's own record came, which nothing but its files is known without. */
    private val record: LocalTitlePayload?,
    val files: List<LocalFilePayload>,
    /** What each device last said it has of the title. */
    val holdings: Map<DeviceId, HeldTitle>,
    /** What the page asked devices to do with it that they haven't done yet. */
    val requests: Map<DeviceId, LibraryRequest>,
    /** Whether the account has more of it than this server can read, which changing it would tear apart. */
    val isOfNewerApp: Boolean,
) {
    private val folder = TitleFolder(type, files.map { TitleFilePath(it.path, it.content.value.isPictureFolder) })

    val detailsFile: LocalFileContent? = file(LocalTitleDetailsFile.NAME)

    private val detailsText = detailsFile?.text?.let(::DetailsText)

    /** What the title's `details.json` says; null without one, or with one that can't be read. */
    val details: LocalTitleDetails? get() = detailsText?.details

    /** What is wrong with the title's `details.json`. */
    internal val detailsProblem: String?
        get() = if (detailsFile != null && detailsText == null) TOO_LONG else detailsText?.problem

    /** What the title's files say about it inside, as the device that read them wrote it. */
    val insideText: String? = record?.inside?.value

    val inside: LocalTitleDetails? = insideText?.let { text ->
        try {
            LocalTitleDetailsFile.readSent(text)
        } catch (_: UnreadableDetailsException) {
            null
        }
    }

    /** The cover that is in its first chapter; null as well where it has one of its own. */
    val chapterCover: SyncedFile? get() = record?.cover?.value

    val name: String = details?.title ?: inside?.title ?: id.folder

    /** Where the chapters lie that are there, in reading order. */
    private val chapterPaths get() = folder.chapterPaths(details).filter(folder::contains)

    val chapterCount: Int get() = chapterPaths.count()

    val firstChapter: LocalFilePayload? get() =
        chapterPaths.firstOrNull()?.let { path -> files.find { it.path == path } }

    /** Where the cover is that is a file of the title's own. */
    val coverPath: String? get() = folder.pathOf(TitlePicture.COVER, details)

    internal val listed: ListedLocalTitle
        get() = ListedLocalTitle(
            key = key,
            type = type,
            name = name,
            cover = coverPath?.let(::file)?.file ?: chapterCover,
            author = details?.author ?: inside?.author,
            genre = details?.genre ?: inside?.genre.orEmpty(),
            addedAt = files.minOfOrNull { it.content.at.physicalMillis } ?: 0,
            chapterCount = chapterCount,
            fileCount = files.size,
            stored = files.map { it.content.value }.filter { it.sender == null }
                .let { arrived -> HeldFiles(arrived.size, arrived.sumOf { it.file.size }) },
            holdings = holdings,
            requests = requests,
        )

    fun file(path: String): LocalFileContent? = files.find { it.path == path }?.content?.value

    private companion object {
        const val TOO_LONG = "It is larger than ${LocalFileContent.MAX_TEXT_BYTES / (1024 * 1024)} MB."
    }
}
