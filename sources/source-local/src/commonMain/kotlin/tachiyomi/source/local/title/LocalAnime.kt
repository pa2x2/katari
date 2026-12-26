package tachiyomi.source.local.title

import dev.icerock.moko.resources.StringResource
import eu.kanade.tachiyomi.source.entry.EntryMedia
import eu.kanade.tachiyomi.source.entry.EntryType
import tachiyomi.source.local.details.LocalTitleDetailsReader
import tachiyomi.source.local.image.LocalCoverManager
import tachiyomi.source.local.io.LocalSourceFileSystem

/** Anime and films: each video file is an episode. */
internal class LocalAnime(
    fileSystem: LocalSourceFileSystem,
    coverManager: LocalCoverManager,
    detailsReader: LocalTitleDetailsReader,
    localize: (StringResource) -> String,
) : LocalFileTitles(fileSystem, coverManager, detailsReader, localize) {
    override val type = EntryType.ANIME

    override fun getMedia(chapterUrl: String): EntryMedia? = null
}
