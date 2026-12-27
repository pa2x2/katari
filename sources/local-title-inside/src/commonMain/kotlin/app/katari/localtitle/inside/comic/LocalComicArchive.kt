package app.katari.localtitle.inside.comic

import app.katari.core.archive.ArchiveReader
import eu.kanade.tachiyomi.source.entry.EntryImagePage
import eu.kanade.tachiyomi.util.lang.compareToCaseInsensitiveNaturalOrder
import tachiyomi.core.metadata.comicinfo.COMIC_INFO_FILE
import java.io.InputStream

/** An archive of pictures. [isPicture] tells a page from other files by its name, or else by what is in it. */
class LocalComicArchive(
    private val archive: ArchiveReader,
    private val isPicture: (name: String, open: () -> InputStream) -> Boolean,
) : LocalComicFile, AutoCloseable by archive {

    override fun pages(): List<EntryImagePage> =
        readPictures { names -> names.mapIndexed { index, name -> EntryImagePage(index, name) }.toList() }

    override fun cover(): ByteArray? =
        readPictures { it.firstOrNull() }?.let(archive::getInputStream)?.use(InputStream::readBytes)

    override fun titleInside() = readComicInfo()?.titleInside()

    override fun chapterInside() = readComicInfo()?.chapterInside()

    private fun readComicInfo() = archive.getInputStream(COMIC_INFO_FILE)?.let(ComicInfoReader::read)

    private fun <T> readPictures(read: (Sequence<String>) -> T): T = archive.useEntries { entries ->
        val names = entries
            .sortedWith { a, b -> a.name.compareToCaseInsensitiveNaturalOrder(b.name) }
            .filter { it.isFile && isPicture(it.name) { archive.getInputStream(it.name)!! } }
            .map { it.name }
        read(names)
    }
}
