package app.katari.entry.interactions.anime.runtime

import app.katari.core.platform.network.NetworkConnectivity
import app.katari.core.platform.power.ScreenIdleInhibitor
import app.katari.entry.interactions.anime.media.immersive.AnimeClipPlatform
import app.katari.entry.interactions.anime.media.immersive.AnimeImmersiveClips
import app.katari.entry.interactions.settings.AnimePlayerPreferences
import app.katari.video.engine.spi.VideoEngine
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import eu.kanade.tachiyomi.ui.video.player.AnimePlayerBasePreferences
import eu.kanade.tachiyomi.ui.video.player.VideoStreamResolver
import tachiyomi.domain.entry.repository.EntryProgressRepository

/**
 * Anime's clips in the immersive feed, alike on every platform: each plays them in its engine, binds the
 * [AnimeClipPlatform] that takes the viewer's input and keeps the screen awake, and answers the feed's immersive
 * processor, a platform facility, with these.
 */
@ContributesTo(AppScope::class)
@BindingContainer
object AnimeImmersiveBindings {
    @Provides
    @SingleIn(AppScope::class)
    internal fun clips(
        entryProgressRepository: EntryProgressRepository,
        resolveVideoStream: () -> VideoStreamResolver,
        videoEngine: () -> VideoEngine,
        basePreferences: () -> AnimePlayerBasePreferences,
        playerPreferences: AnimePlayerPreferences,
        clipPlatform: AnimeClipPlatform,
        screenIdleInhibitor: ScreenIdleInhibitor,
        network: NetworkConnectivity,
    ): AnimeImmersiveClips = AnimeImmersiveClips(
        entryProgressRepository = entryProgressRepository,
        resolveVideoStream = resolveVideoStream,
        videoEngine = videoEngine,
        basePreferences = basePreferences,
        playerPreferences = playerPreferences,
        clipPlatform = clipPlatform,
        screenIdleInhibitor = screenIdleInhibitor,
        network = network,
    )
}
