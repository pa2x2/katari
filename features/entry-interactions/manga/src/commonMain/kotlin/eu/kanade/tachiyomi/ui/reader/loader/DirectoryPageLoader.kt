package eu.kanade.tachiyomi.ui.reader.loader

import app.katari.core.image.decode.isImageFile
import app.katari.entry.interactions.manga.download.music.ChapterMusicManifest
import eu.kanade.tachiyomi.source.model.Page
import eu.kanade.tachiyomi.ui.reader.model.ReaderPage
import eu.kanade.tachiyomi.util.lang.compareToCaseInsensitiveNaturalOrder
import tachiyomi.core.common.storage.StorageFile
import tachiyomi.core.common.storage.openInputStream

/**
 * Loader used to load a chapter from a directory given on [file].
 */
internal class DirectoryPageLoader(val file: StorageFile) : PageLoader() {

    override var isLocal: Boolean = true

    /** The chapter's music tracks by file name, which pages carry as their music key. */
    private var tracks: Map<String, StorageFile> = emptyMap()

    override suspend fun getPages(): List<ReaderPage> {
        val files = file.listFiles().orEmpty()
        val music = files.firstOrNull { it.name == ChapterMusicManifest.FILE_NAME }
            ?.openInputStream()
            ?.use { ChapterMusicManifest.decode(it.reader().readText()) }
        if (music != null) {
            tracks = files.filter { it.name in music.tracks.values }.associateBy { it.name.orEmpty() }
        }
        return files
            .filter {
                !it.isDirectory &&
                    !ChapterMusicManifest.isChapterMusicFile(it.name) &&
                    isImageFile(it.name) { it.openInputStream() }
            }
            .sortedWith { f1, f2 -> f1.name.orEmpty().compareToCaseInsensitiveNaturalOrder(f2.name.orEmpty()) }
            .mapIndexed { i, file ->
                val streamFn = { file.openInputStream() }
                ReaderPage(i, musicKey = music?.trackOf(file.name)).apply {
                    stream = streamFn
                    status = Page.State.Ready
                }
            }
    }

    override suspend fun musicUri(page: ReaderPage): String? = page.musicKey?.let(tracks::get)?.uri
}
