package app.katari.entry.interactions.anime.download

import app.katari.entry.interactions.download.EntryChapterMove
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import logcat.LogPriority
import tachiyomi.core.common.storage.StorageFile
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.source.service.SourceManager

/** Moves episode downloads to where their episodes look for them now. */
internal class AnimeDownloadMover(
    private val provider: AnimeDownloadProvider,
    private val cache: AnimeDownloadCache,
    private val sourceManager: SourceManager,
) {
    /** See [app.katari.entry.interactions.download.EntryDownloadProcessor.moveDownloads]. */
    suspend fun move(from: Entry, to: Entry, moves: List<EntryChapterMove>) = withIOContext {
        val fromDir = provider.findAnimeDir(from.downloadFolderTitle, sourceManager.getOrStub(from.source))
            ?: return@withIOContext
        val downloads = moves.mapNotNull { move -> fromDir.findDownload(move.former)?.let { move.current to it } }
        if (downloads.isEmpty()) return@withIOContext
        val toDir = provider.getAnimeDir(to.downloadFolderTitle, sourceManager.getOrStub(to.source)).getOrThrow()
        val sameFolder = fromDir.uri == toDir.uri

        val left = mutableSetOf<String>()
        val arrived = mutableSetOf<String>()
        try {
            downloads.forEach { (episode, download) ->
                val formerName = checkNotNull(download.name) { "Episode download has no name" }
                if (sameFolder && formerName in provider.getValidEpisodeDirNames(episode.name, episode.url)) {
                    return@forEach
                }
                // Where the storage ignores case, a download whose name only changes its capitalization is found as both
                val present = toDir.findDownload(episode)
                if (present != null && !(sameFolder && present.name.equals(formerName, ignoreCase = true))) {
                    if (download.delete()) left += formerName
                    return@forEach
                }
                val name = provider.getEpisodeDirName(episode.name, episode.url)
                if (provider.moveEpisodePackage(fromDir, formerName, toDir, name)) {
                    left += formerName
                    arrived += name
                } else {
                    logcat(LogPriority.ERROR) { "Failed to move episode download: $formerName" }
                }
            }
        } finally {
            withContext(NonCancellable) {
                if (left.isNotEmpty()) cache.removeEpisodeDirs(left, from)
                cache.addEpisodes(arrived, toDir, to)
            }
        }
        if (!sameFolder && fromDir.listFiles()?.isEmpty() == true && fromDir.delete()) cache.removeAnime(from)
    }

    private fun StorageFile.findDownload(episode: EntryChapter): StorageFile? =
        provider.getValidEpisodeDirNames(episode.name, episode.url).firstNotNullOfOrNull(::findFile)
}
