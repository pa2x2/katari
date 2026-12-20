package eu.kanade.tachiyomi.source.aniyomi.playback

import eu.kanade.tachiyomi.animesource.model.Hoster
import eu.kanade.tachiyomi.animesource.model.Video
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap

/**
 * One episode's servers and their videos, shared by every call about the episode while it is cached: picking another
 * server or resolving a stream reuses what has loaded. Loads run in [scope], so a server still loading when the episode
 * opened elsewhere finishes for a later switch; one that failed or listed nothing loads again when next asked, so a
 * retry reaches the site. A hoster that came with its videos is never fetched; extensions-lib 14 sources wrap theirs
 * in a single [Hoster.NO_HOSTER_LIST] hoster, which isn't shown as a server.
 */
internal class EpisodeServers(
    hosters: List<Hoster>,
    private val scope: CoroutineScope,
    private val sortVideos: (List<Video>) -> List<Video>,
    private val fetchVideos: suspend (Hoster) -> List<Video>,
) {
    val options: List<ServerOption> = distinctKeys(hosters.map { it.hosterName }).zip(hosters, ::ServerOption)

    val showsServers: Boolean = hosters.singleOrNull()?.hosterName != Hoster.NO_HOSTER_LIST

    private val loads = ConcurrentHashMap<String, Deferred<List<Video>>>()
    private val loaded = ConcurrentHashMap<String, List<Video>>()

    /** The server last opened, whose streams the host resolves next. */
    @Volatile
    private var openedKey: String? = null

    /**
     * Fails with an [IOException] when [scope] ends while it waits, as it does once the source is unloaded: the
     * loads' cancellation isn't the caller's, who would otherwise take it for its own and stop without an answer.
     */
    suspend fun open(requestedKey: String?, deadlineMs: Long): ServerPick? = try {
        pickServer(options, requestedKey, deadlineMs, ::load)?.also { openedKey = it.server.key }
    } catch (e: CancellationException) {
        currentCoroutineContext().ensureActive()
        throw IOException("The source was unloaded while its servers loaded", e)
    }

    /** The video listed under [streamKey], looked up on the server last opened first. */
    fun video(streamKey: String): Video? = options
        .sortedByDescending { it.key == openedKey }
        .firstNotNullOfOrNull { option ->
            val videos = loaded[option.key] ?: return@firstNotNullOfOrNull null
            videos.getOrNull(distinctKeys(videos.map(Video::videoTitle)).indexOf(streamKey))
        }

    private fun load(option: ServerOption): Deferred<List<Video>> = loads.computeIfAbsent(option.key) {
        val listed = option.hoster.videoList
        if (listed != null) {
            CompletableDeferred(sortVideos(listed).also { loaded[option.key] = it })
        } else {
            scope.async { fetchSorted(option).also { loaded[option.key] = it } }
        }
    }

    private suspend fun fetchSorted(option: ServerOption): List<Video> {
        val videos = try {
            sortVideos(fetchVideos(option.hoster))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            logcat(LogPriority.WARN, e) { "Server '${option.key}' couldn't list its videos" }
            emptyList()
        }
        if (videos.isEmpty()) loads.remove(option.key)
        return videos
    }
}
