package app.katari.sync.server.localtitle

import app.katari.localtitle.details.LocalTitleDetails
import app.katari.localtitle.details.LocalTitleDetailsFile
import app.katari.localtitle.details.TitlePicture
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
) {
    private val folder = TitleFolder(type, files.map { TitleFilePath(it.path, it.content.value.isPictureFolder) })

    val detailsFile: LocalFileContent? = file(LocalTitleDetailsFile.NAME)

    private val detailsText = detailsFile?.text?.let(::DetailsText)

    /** What the title's `details.json` says; null without one, or with one that can't be read. */
    val details: LocalTitleDetails? get() = detailsText?.details

    /** What is wrong with the title's `details.json`. */
    internal val detailsProblem: String? get() = detailsText?.problem

    /** What the title's files say about it inside. */
    val inside: LocalTitleDetails? = record?.inside?.value?.let { DetailsText(it).details }

    /** The cover that is in its first chapter; null as well where it has one of its own. */
    val chapterCover: SyncedFile? get() = record?.cover?.value

    val name: String = details?.title ?: inside?.title ?: id.folder

    val chapterCount: Int get() = folder.chapterPaths(details).size

    val firstChapter: LocalFilePayload? get() =
        folder.chapterPaths(details).firstOrNull()?.let { path -> files.find { it.path == path } }

    /** Where the cover is that is a file of the title's own. */
    val coverPath: String? get() = folder.pathOf(TitlePicture.COVER, details)

    val cover: SyncedFile? get() = coverPath?.let(::file)?.file ?: chapterCover

    /** What of the title has reached the server. */
    val stored: HeldFiles
        get() = files.map { it.content.value }.filter { it.sender == null }
            .let { arrived -> HeldFiles(arrived.size, arrived.sumOf { it.file.size }) }

    fun file(path: String): LocalFileContent? = files.find { it.path == path }?.content?.value
}
