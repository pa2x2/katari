package app.katari.sync.server.localtitle

import app.katari.localtitle.chapter.ChapterFinder
import app.katari.localtitle.details.LocalTitleDetails
import app.katari.localtitle.details.LocalTitleDetailsFile
import app.katari.localtitle.details.TitlePicture
import app.katari.localtitle.details.UnknownDetailsFieldException
import app.katari.localtitle.details.UnreadableDetailsException
import app.katari.localtitle.file.TitleFilePath
import app.katari.localtitle.file.TitleFileTree
import app.katari.localtitle.file.isPictureFile
import app.katari.sync.protocol.device.DeviceId
import app.katari.sync.records.localtitle.HeldFiles
import app.katari.sync.records.localtitle.HeldTitle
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
) {
    private val folder = TitleFileTree.of(
        files.map { TitleFilePath(it.path, it.content.value.isPictureFolder) },
    )

    /** What the title's `details.json` says; null without one, or with one that can't be read. */
    val details: LocalTitleDetails? =
        files.find { it.path == LocalTitleDetailsFile.NAME }?.content?.value?.text?.let(::read)

    val name: String = details?.title ?: record?.inside?.value?.let(::read)?.title ?: id.folder

    val chapterCount: Int get() = ChapterFinder(type) { it }.chapterPaths(folder, details)
        .count { folder.find(it) != null }

    val cover: SyncedFile? get() = pictureOf(TitlePicture.COVER) ?: record?.cover?.value

    /** What of the title has reached the server. */
    val stored: HeldFiles
        get() = files.map { it.content.value }.filter { it.sender == null }
            .let { arrived -> HeldFiles(arrived.size, arrived.sumOf { it.file.size }) }

    private fun pictureOf(picture: TitlePicture): SyncedFile? {
        val path = picture.listedIn(details)
            ?: folder.files().map { it.name }.find { picture.isNamedBy(it) && isPictureFile(it) }
            ?: return null
        return files.find { it.path == path }?.content?.value?.file
    }

    private fun read(text: String): LocalTitleDetails? = try {
        LocalTitleDetailsFile.read(text)
    } catch (_: UnreadableDetailsException) {
        null
    } catch (_: UnknownDetailsFieldException) {
        null
    }
}
