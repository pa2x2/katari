package app.katari.entry.interactions.anime.media.immersive

import app.katari.core.platform.PlatformContext
import app.katari.core.platform.network.NetworkConnectivity
import app.katari.core.platform.power.ScreenIdleInhibitor
import app.katari.entry.interactions.anime.state.resumePositionMs
import app.katari.entry.interactions.media.EntryImmersiveHandle
import app.katari.entry.interactions.media.EntryImmersiveRenderer
import app.katari.entry.interactions.runtime.EntryImmersiveLoadMode
import app.katari.entry.interactions.runtime.EntryImmersiveProcessor
import app.katari.entry.interactions.settings.AnimePlayerPreferences
import app.katari.video.engine.spi.VideoEngine
import eu.kanade.tachiyomi.source.entry.EntryType
import eu.kanade.tachiyomi.source.entry.UnifiedSource
import eu.kanade.tachiyomi.ui.video.player.AnimePlayerBasePreferences
import eu.kanade.tachiyomi.ui.video.player.ResolveVideoStream
import eu.kanade.tachiyomi.ui.video.player.VideoStreamResolver
import eu.kanade.tachiyomi.ui.video.player.mediacontrols.VideoMetadata
import eu.kanade.tachiyomi.ui.video.player.subtitle.VideoSubtitleAppearance
import eu.kanade.tachiyomi.ui.video.player.subtitle.ownSubtitleLook
import eu.kanade.tachiyomi.ui.video.player.subtitle.subtitleDefault
import eu.kanade.tachiyomi.ui.video.player.toProblem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.entry.model.asEntryCover
import tachiyomi.domain.entry.model.progressResourceKey
import tachiyomi.domain.entry.repository.EntryProgressRepository
import tachiyomi.i18n.platform.stringResource

/**
 * Anime's clips in the immersive feed, alike on every platform: an episode's stream, resolved as the player resolves
 * it, played muted from where it was left in the platform's engine, with the [clipPlatform]'s input. A clip is a
 * preview: it follows the episode's saved place and never moves it.
 */
internal class AnimeImmersiveClips(
    private val entryProgressRepository: EntryProgressRepository,
    private val resolveVideoStream: () -> VideoStreamResolver,
    private val videoEngine: () -> VideoEngine,
    private val basePreferences: () -> AnimePlayerBasePreferences,
    private val playerPreferences: AnimePlayerPreferences,
    private val clipPlatform: AnimeClipPlatform,
    private val screenIdleInhibitor: ScreenIdleInhibitor,
    private val network: NetworkConnectivity,
) : EntryImmersiveProcessor {
    override val loadMode = EntryImmersiveLoadMode.FIRST_READING_CHILD

    // Two, so skipping quickly through clips finds the next one open
    override val preloadAhead: Int = 2

    override suspend fun load(
        context: PlatformContext,
        entry: Entry,
        chapter: EntryChapter?,
        source: UnifiedSource,
    ): EntryImmersiveHandle {
        requireNotNull(chapter) { "Anime immersive loading requires a reading child" }
        val resolver = resolveVideoStream()
        val listed = resolver(entryId = entry.id, chapterId = chapter.id, ownerEntryId = entry.id)
        val result = when (listed) {
            is ResolveVideoStream.Result.Success -> resolver.resolveLink(
                listed,
                resolvedStreams = null,
                explicitPick = false,
            )
            is ResolveVideoStream.Result.Error -> listed
        }
        return when (result) {
            is ResolveVideoStream.Result.Success -> EntryImmersiveHandle.Playback(
                entryType = EntryType.ANIME,
                chapterId = chapter.id,
                stream = result.stream,
                delegate = AnimeImmersiveEpisode(
                    child = chapter,
                    subtitleKey = result.preferences.subtitleKey,
                    subtitleAppearance = result.preferences.ownSubtitleLook() ?: playerPreferences.subtitleDefault(),
                    metadata = VideoMetadata(
                        title = chapter.name,
                        series = entry.title,
                        episodePreviewUrl = chapter.previewUrl,
                        cover = entry.asEntryCover(),
                    ),
                ),
            )
            is ResolveVideoStream.Result.Error -> throw result.reason.clipError(context)
        }
    }

    override fun renderer(handle: EntryImmersiveHandle): EntryImmersiveRenderer {
        val playback = handle as? EntryImmersiveHandle.Playback
            ?: error("Anime immersive feed received non-playback media")
        val episode = playback.delegate as? AnimeImmersiveEpisode
            ?: error("Anime immersive feed received media it didn't load")
        return AnimeImmersiveRenderer(
            handle = playback,
            savedPositionMs = savedPositionMs(episode.child),
            savedSubtitleKey = episode.subtitleKey,
            subtitleAppearance = episode.subtitleAppearance,
            metadata = episode.metadata,
            videoEngineProvider = videoEngine,
            basePreferencesProvider = basePreferences,
            platform = clipPlatform,
            screenIdleInhibitor = screenIdleInhibitor,
            network = network,
        )
    }

    override fun release(handle: EntryImmersiveHandle) = Unit

    /** Where the episode resumes, as the player and other devices save it. */
    private fun savedPositionMs(child: EntryChapter): Flow<Long> =
        entryProgressRepository.getByChapterIdAsFlow(child.id)
            .map { states ->
                states.firstOrNull { it.contentKey.isEmpty() && it.resourceKey == child.progressResourceKey }
                    ?.resumePositionMs
                    ?: 0L
            }
            .distinctUntilChanged()
}

/** The episode a clip shows, the title's subtitle pick it shows as the player would, and how media controls name it. */
private data class AnimeImmersiveEpisode(
    val child: EntryChapter,
    val subtitleKey: String?,
    val subtitleAppearance: VideoSubtitleAppearance,
    val metadata: VideoMetadata,
)

/** The source's own error, for the feed to word as any other of its errors, or why there is no stream to play. */
private fun ResolveVideoStream.Reason.clipError(context: PlatformContext): Throwable = when (this) {
    is ResolveVideoStream.Reason.StreamFetchFailed -> cause
    else -> IllegalStateException(context.stringResource(toProblem().cause.title))
}
