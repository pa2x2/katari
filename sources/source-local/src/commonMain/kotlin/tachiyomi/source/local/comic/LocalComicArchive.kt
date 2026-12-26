package tachiyomi.source.local.comic

import app.katari.core.archive.ArchiveReader
import app.katari.core.image.decode.isImageFile
import eu.kanade.tachiyomi.source.entry.EntryImagePage
import eu.kanade.tachiyomi.util.lang.compareToCaseInsensitiveNaturalOrder
import tachiyomi.core.metadata.comicinfo.COMIC_INFO_FILE
import tachiyomi.source.local.LocalEntryChapterMetadata
import tachiyomi.source.local.LocalEntryMetadata
import tachiyomi.source.local.metadata.copyFromComicInfo
import java.io.InputStream

internal class LocalComicArchive(
    private val archive: ArchiveReader,
    private val comicInfo: ComicInfoReader,
) : LocalComicFile, AutoCloseable by archive {

    override fun pages(): List<EntryImagePage> =
        readPictures { names -> names.mapIndexed { index, name -> EntryImagePage(index, name) }.toList() }

    override fun cover(): ByteArray? =
        readPictures { it.firstOrNull() }?.let(archive::getInputStream)?.use(InputStream::readBytes)

    override fun fillMetadata(entry: LocalEntryMetadata) {
        readComicInfo()?.let(entry::copyFromComicInfo)
    }

    override fun fillMetadata(chapter: LocalEntryChapterMetadata) {
        readComicInfo()?.let(chapter::copyFromComicInfo)
    }

    private fun readComicInfo() = archive.getInputStream(COMIC_INFO_FILE)?.let(comicInfo::read)

    private fun <T> readPictures(read: (Sequence<String>) -> T): T = archive.useEntries { entries ->
        val names = entries
            .sortedWith { a, b -> a.name.compareToCaseInsensitiveNaturalOrder(b.name) }
            .filter { it.isFile && isImageFile(it.name) { archive.getInputStream(it.name)!! } }
            .map { it.name }
        read(names)
    }
}
