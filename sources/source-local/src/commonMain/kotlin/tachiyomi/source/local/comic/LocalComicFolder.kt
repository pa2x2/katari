package tachiyomi.source.local.comic

import app.katari.core.image.decode.isImageFile
import app.katari.localtitle.inside.comic.ComicInfoReader
import app.katari.localtitle.inside.comic.LocalComicFile
import app.katari.localtitle.inside.comic.chapterInside
import app.katari.localtitle.inside.comic.titleInside
import eu.kanade.tachiyomi.source.entry.EntryImagePage
import eu.kanade.tachiyomi.util.lang.compareToCaseInsensitiveNaturalOrder
import tachiyomi.core.common.storage.ListedStorageFile
import tachiyomi.core.common.storage.StorageFile
import tachiyomi.core.common.storage.openInputStream
import tachiyomi.core.metadata.comicinfo.COMIC_INFO_FILE
import java.io.InputStream

/** A folder of pictures. */
internal class LocalComicFolder(private val folder: StorageFile) : LocalComicFile {

    override fun pages(): List<EntryImagePage> =
        pictures().mapIndexed { index, picture -> EntryImagePage(index, picture.file.uri, picture.file.uri) }.toList()

    override fun cover(): ByteArray? = pictures().firstOrNull()?.file?.openInputStream()?.use(InputStream::readBytes)

    override fun titleInside() = readComicInfo()?.titleInside()

    override fun chapterInside() = readComicInfo()?.chapterInside()

    private fun readComicInfo() = folder.findFile(COMIC_INFO_FILE)?.let { ComicInfoReader.read(it.openInputStream()) }

    private fun pictures(): Sequence<ListedStorageFile> = folder.listWithDetails()
        .sortedWith { a, b -> a.name.orEmpty().compareToCaseInsensitiveNaturalOrder(b.name.orEmpty()) }
        .asSequence()
        .filter { it.isPicture() }

    override fun close() = Unit

    companion object {
        // Mostly the names tell, which Android's storage lists in half the time it takes to give the details
        fun holdsPictures(folder: StorageFile): Boolean =
            folder.listFiles().orEmpty().any { isImageFile(it.name) } || folder.listWithDetails().any { it.isPicture() }

        private fun ListedStorageFile.isPicture() = !isDirectory && isImageFile(name) { file.openInputStream() }
    }
}
