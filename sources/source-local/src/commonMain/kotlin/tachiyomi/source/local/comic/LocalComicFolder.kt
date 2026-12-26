package tachiyomi.source.local.comic

import app.katari.core.image.decode.isImageFile
import eu.kanade.tachiyomi.source.entry.EntryImagePage
import eu.kanade.tachiyomi.util.lang.compareToCaseInsensitiveNaturalOrder
import tachiyomi.core.common.storage.ListedStorageFile
import tachiyomi.core.common.storage.StorageFile
import tachiyomi.core.metadata.comicinfo.COMIC_INFO_FILE
import tachiyomi.source.local.LocalEntryChapterMetadata
import tachiyomi.source.local.LocalEntryMetadata
import tachiyomi.source.local.metadata.copyFromComicInfo
import java.io.InputStream

/** A folder of pictures. */
internal class LocalComicFolder(
    private val folder: StorageFile,
    private val comicInfo: ComicInfoReader,
) : LocalComicFile {

    override fun pages(): List<EntryImagePage> =
        pictures().mapIndexed { index, picture -> EntryImagePage(index, picture.file.uri, picture.file.uri) }.toList()

    override fun cover(): ByteArray? = pictures().firstOrNull()?.file?.openInputStream()?.use(InputStream::readBytes)

    override fun fillMetadata(entry: LocalEntryMetadata) {
        readComicInfo()?.let(entry::copyFromComicInfo)
    }

    override fun fillMetadata(chapter: LocalEntryChapterMetadata) {
        readComicInfo()?.let(chapter::copyFromComicInfo)
    }

    private fun readComicInfo() = folder.findFile(COMIC_INFO_FILE)?.let { comicInfo.read(it.openInputStream()) }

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
