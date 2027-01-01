package app.katari.entry.interactions.anime.runtime

import app.katari.core.metro.StartupWarmup
import app.katari.core.platform.storage.AppPrivateDirectories
import app.katari.entry.interactions.anime.media.immersive.AnimeClipPlatform
import app.katari.entry.interactions.anime.media.immersive.AnimeImmersiveClips
import app.katari.entry.interactions.anime.media.immersive.AnimeImmersiveProcessor
import app.katari.entry.interactions.anime.media.immersive.ClipMediaControls
import app.katari.entry.interactions.anime.media.immersive.PointerAnimeClipPlatform
import app.katari.entry.interactions.anime.navigation.AnimeOpenProcessor
import app.katari.entry.interactions.media.EntryMediaCacheArtifact
import app.katari.entry.interactions.media.EntryMediaCacheProvider
import app.katari.entry.interactions.navigation.EntryOpenProcessor
import app.katari.entry.interactions.player.AnimePlayer
import app.katari.entry.interactions.player.AnimePlayerDestination
import app.katari.entry.interactions.player.AnimePlayerMediaControls
import app.katari.entry.interactions.runtime.EntryImmersiveProcessor
import app.katari.entry.interactions.runtime.EntryTypeKey
import app.katari.entry.interactions.settings.AnimePlayerDevicePreferences
import app.katari.entry.interactions.settings.AnimePlayerPreferences
import app.katari.entry.viewer.settings.ViewerSettingBinder
import app.katari.video.engine.mpv.MpvVideoEngine
import app.katari.video.engine.spi.VideoEngine
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.IntoMap
import dev.zacsweers.metro.IntoSet
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import eu.kanade.tachiyomi.network.NetworkHelper
import eu.kanade.tachiyomi.source.entry.EntryType
import eu.kanade.tachiyomi.ui.video.player.DesktopVideoPlayer
import java.io.File

/**
 * The desktop's player: episodes open in the screen the app's [AnimePlayerDestination] shows, and play in mpv, the
 * desktop's only engine (D001), as the immersive feed's clips do, taking the mouse and keys.
 */
@ContributesTo(AppScope::class)
@BindingContainer
object AnimeDesktopPlayerBindings {
    @Provides
    @IntoMap
    @EntryTypeKey(EntryType.ANIME)
    internal fun open(destination: AnimePlayerDestination): EntryOpenProcessor = AnimeOpenProcessor(destination)

    @Provides
    @SingleIn(AppScope::class)
    internal fun videoEngine(
        networkHelper: NetworkHelper,
        devicePreferences: AnimePlayerDevicePreferences,
        directories: AppPrivateDirectories,
    ): VideoEngine =
        MpvVideoEngine(
            networkHelper,
            devicePreferences.hardwareDecoding::get,
            File(directories.cache.toFile(), "mpv-shaders"),
        )

    @Provides
    @IntoSet
    internal fun videoGpuCheckWarmup(): StartupWarmup = StartupWarmup(MpvVideoEngine::checkGpu)

    @Provides
    internal fun player(player: DesktopVideoPlayer): AnimePlayer = player

    @Provides
    internal fun clipPlatform(
        binder: ViewerSettingBinder,
        preferences: AnimePlayerPreferences,
        devicePreferences: AnimePlayerDevicePreferences,
        mediaControls: AnimePlayerMediaControls,
    ): AnimeClipPlatform = PointerAnimeClipPlatform(
        binder,
        preferences,
        devicePreferences,
        ClipMediaControls(mediaControls),
    )

    @Provides
    @IntoMap
    @EntryTypeKey(EntryType.ANIME)
    internal fun immersive(clips: AnimeImmersiveClips): EntryImmersiveProcessor = AnimeImmersiveProcessor(clips)

    // mpv keeps what it reads ahead in memory, so there is no playback cache to measure or clear
    @Provides
    @IntoMap
    @EntryTypeKey(EntryType.ANIME)
    internal fun mediaCache(): EntryMediaCacheProvider = object : EntryMediaCacheProvider {
        override val artifacts: List<EntryMediaCacheArtifact> = emptyList()
    }
}
