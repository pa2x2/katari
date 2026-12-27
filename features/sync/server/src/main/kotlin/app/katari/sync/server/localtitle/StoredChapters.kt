package app.katari.sync.server.localtitle

import app.katari.core.archive.ArchiveReader
import app.katari.core.archive.EpubReader
import app.katari.localtitle.chapter.ChapterInside
import app.katari.localtitle.details.LocalTitleDetails
import app.katari.localtitle.file.BookFormat
import app.katari.localtitle.file.ComicFormat
import app.katari.localtitle.file.isPictureFile
import app.katari.localtitle.inside.OpenChapter
import app.katari.localtitle.inside.book.LocalEpub
import app.katari.localtitle.inside.comic.ComicInfoReader
import app.katari.localtitle.inside.comic.LocalComicArchive
import app.katari.localtitle.inside.comic.LocalComicEpub
import app.katari.localtitle.inside.comic.titleInside
import app.katari.sync.protocol.file.FileCategory
import app.katari.sync.records.payload.SyncedFile
import app.katari.sync.server.file.FileTransfers
import app.katari.sync.server.file.RecentlyUsed
import app.katari.sync.server.file.StoredFile
import eu.kanade.tachiyomi.source.entry.EntryType
import org.slf4j.LoggerFactory
import java.nio.file.Path
import kotlin.io.path.inputStream

/**
 * What the chapters in accounts' local titles say inside, as a device reads them. PDFs aren't read here
 * (`:sources:local-title-inside`): a device that has the title's first chapter adds what one says.
 */
internal class StoredChapters(private val files: FileTransfers) {
    private val chapters = RecentlyUsed<Content, Read<ChapterInside?>>(REMEMBERED_CHAPTERS)
    private val titles = RecentlyUsed<Content, Read<TitleInside>>(REMEMBERED_CHAPTERS)

    /** What the [chapter] says about itself; null for one that says nothing or can't be read here. */
    fun chapterInside(accountId: Long, type: EntryType, chapter: TitleContent): ChapterInside? {
        val content = Content(accountId, type, chapter.format, chapter.sha256 ?: return null)
        return chapters[content]?.value
            ?: read(content, chapter, OpenChapter::chapterInside).also { chapters[content] = Read(it) }
    }

    /** What the title's first [chapter] says about the title, with the cover in it kept as a file of the account. */
    fun titleInside(accountId: Long, type: EntryType, chapter: TitleContent): TitleInside {
        val content = Content(accountId, type, chapter.format, chapter.sha256 ?: return TitleInside.NOTHING)
        titles[content]?.value?.takeIf { it.isKept(accountId) }?.let { return it }
        val inside = read(content, chapter) { open ->
            TitleInside(open.titleInside(), open.cover()?.takeIf { it.isNotEmpty() }?.let { keep(accountId, it) })
        }
        return (inside ?: TitleInside.NOTHING).also { titles[content] = Read(it) }
    }

    /** What the `ComicInfo.xml` in a comic's folder says about it, whose content is [sha256]. */
    fun comicInfo(accountId: Long, sha256: String): LocalTitleDetails? =
        files.download(accountId, FileCategory.LOCAL_TITLE, sha256)
            ?.let { path -> readOrNull { ComicInfoReader.read(path.inputStream()).titleInside() } }

    private fun <T : Any> read(content: Content, chapter: TitleContent, read: (OpenChapter) -> T?): T? {
        val path = files.download(content.accountId, FileCategory.LOCAL_TITLE, content.sha256) ?: return null
        return readOrNull { open(content.type, chapter, path)?.use(read) }
    }

    private fun open(type: EntryType, chapter: TitleContent, path: Path): OpenChapter? = when (type) {
        EntryType.MANGA -> when (if (chapter.isPictureFolder) ComicFormat.ARCHIVE else ComicFormat.of(chapter.path)) {
            // Its names tell a picture here as they do for the devices that don't have the file yet
            ComicFormat.ARCHIVE -> LocalComicArchive(ArchiveReader(path)) { name, _ -> isPictureFile(name) }
            ComicFormat.EPUB -> LocalComicEpub(EpubReader(ArchiveReader(path)))
            null -> null
        }
        EntryType.BOOK -> when (BookFormat.of(chapter.path)) {
            BookFormat.EPUB -> LocalEpub(EpubReader(ArchiveReader(path)))
            BookFormat.PDF, null -> null
        }
        EntryType.ANIME -> null
    }

    private fun <T : Any> readOrNull(read: () -> T?): T? = try {
        read()
    } catch (e: Exception) {
        // It is kept as it is; the device that opens it says what is wrong
        log.warn("Can't read what a local title's file says about itself", e)
        null
    }

    private fun keep(accountId: Long, picture: ByteArray): SyncedFile? =
        files.keep(accountId, FileCategory.LOCAL_TITLE, picture)?.let { SyncedFile(it.sha256, picture.size.toLong()) }

    private fun TitleInside.isKept(accountId: Long): Boolean = cover == null ||
        files.missing(listOf(StoredFile(accountId, FileCategory.LOCAL_TITLE, cover.sha256))).isEmpty()

    private val TitleContent.format get() = if (isPictureFolder) "" else path.substringAfterLast('.', "").lowercase()

    private data class Content(val accountId: Long, val type: EntryType, val format: String, val sha256: String)

    /** So a chapter that says nothing isn't read again to find that. */
    private class Read<T>(val value: T)

    private companion object {
        const val REMEMBERED_CHAPTERS = 5000
        val log = LoggerFactory.getLogger(StoredChapters::class.java)
    }
}

/** What a title's files say about it, and the cover that is in its first chapter. */
internal class TitleInside(val details: LocalTitleDetails?, val cover: SyncedFile?) {
    companion object {
        val NOTHING = TitleInside(details = null, cover = null)
    }
}

/** A file of a title, or the folder of pictures that is one of its chapters. */
internal interface TitleContent {
    /** Where it lies in the title's folder, with `/` between folders. */
    val path: String
    val isPictureFolder: Boolean

    /** Null until the server has it. */
    val sha256: String?
}
