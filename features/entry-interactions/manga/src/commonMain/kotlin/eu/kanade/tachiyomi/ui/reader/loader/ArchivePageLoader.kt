package eu.kanade.tachiyomi.ui.reader.loader

import app.katari.core.archive.ArchiveReader
import app.katari.core.image.decode.isImageFile
import app.katari.entry.interactions.manga.download.music.ChapterMusicManifest
import app.katari.entry.interactions.manga.page.MangaPageStore
import eu.kanade.tachiyomi.source.model.Page
import eu.kanade.tachiyomi.ui.reader.model.ReaderPage
import eu.kanade.tachiyomi.util.lang.compareToCaseInsensitiveNaturalOrder
import okio.buffer
import okio.source
import tachiyomi.core.common.storage.StorageFile

/**
 * Loader used to load a chapter from an archive file. Its music tracks are unpacked into [pageStore] when they play,
 * as the player can only open a file.
 */
internal class ArchivePageLoader(
    private val reader: ArchiveReader,
    private val archive: StorageFile,
    private val pageStore: MangaPageStore,
) : PageLoader() {
    override var isLocal: Boolean = true

    override suspend fun getPages(): List<ReaderPage> {
        var hasMusic = false
        val images = reader.useEntries { entries ->
            entries
                .filter { entry ->
                    if (entry.name == ChapterMusicManifest.FILE_NAME) hasMusic = true
                    entry.isFile &&
                        !ChapterMusicManifest.isChapterMusicFile(entry.name) &&
                        isImageFile(entry.name) { reader.getInputStream(entry.name)!! }
                }
                .sortedWith { f1, f2 -> f1.name.compareToCaseInsensitiveNaturalOrder(f2.name) }
                .toList()
        }
        // Read only when listed, since each read of an entry walks the archive again
        val music = if (hasMusic) {
            reader.getInputStream(ChapterMusicManifest.FILE_NAME)
                ?.use { ChapterMusicManifest.decode(it.reader().readText()) }
        } else {
            null
        }
        return images.mapIndexed { i, entry ->
            ReaderPage(i, musicKey = music?.trackOf(entry.name)).apply {
                stream = { reader.getInputStream(entry.name)!! }
                status = Page.State.Ready
            }
        }
    }

    override suspend fun loadPage(page: ReaderPage) {
        check(!isRecycled)
    }

    override suspend fun musicUri(page: ReaderPage): String? {
        val track = page.musicKey ?: return null
        // The archive's time tells a chapter downloaded again apart from the one whose tracks are stored
        val key = "${archive.uri}:${archive.lastModified()}:$track"
        val file = pageStore.getOrPutMusic(key) { requireNotNull(reader.getInputStream(track)).source().buffer() }
        return file.toPath().toUri().toString()
    }

    override fun recycle() {
        super.recycle()
        reader.close()
    }
}
