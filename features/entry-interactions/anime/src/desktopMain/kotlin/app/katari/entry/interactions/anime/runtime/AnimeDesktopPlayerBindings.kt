package app.katari.entry.interactions.anime.runtime

import app.katari.core.metro.StartupWarmup
import app.katari.core.platform.storage.AppPrivateDirectories
import app.katari.entry.interactions.anime.media.immersive.AnimeClipPlatform
import app.katari.entry.interactions.anime.media.immersive.ClipMediaControls
import app.katari.entry.interactions.anime.media.immersive.DesktopAnimeClipPlatform
import app.katari.entry.interactions.anime.media.immersive.PointerAnimeClipInput
import app.katari.entry.interactions.player.AnimePlayerMediaControls
import app.katari.entry.interactions.settings.AnimePlayerDevicePreferences
import app.katari.entry.interactions.settings.AnimePlayerPreferences
import app.katari.entry.viewer.settings.ViewerSettingBinder
import app.katari.video.engine.mpv.MpvVideoEngine
import app.katari.video.engine.mpv.system.MpvSystem
import app.katari.video.engine.spi.VideoEngine
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.IntoSet
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import eu.kanade.tachiyomi.network.NetworkHelper
import eu.kanade.tachiyomi.ui.video.player.window.DesktopVideoPlayerPlatform
import eu.kanade.tachiyomi.ui.video.player.window.VideoPlayerPlatform
import java.io.File

/**
 * The desktop's player: episodes play in mpv, the desktop's only engine (D001), as the immersive feed's clips do,
 * taking the mouse and keys.
 */
@ContributesTo(AppScope::class)
@BindingContainer
object AnimeDesktopPlayerBindings {
    @Provides
    @SingleIn(AppScope::class)
    internal fun videoEngine(
        networkHelper: NetworkHelper,
        devicePreferences: AnimePlayerDevicePreferences,
        directories: AppPrivateDirectories,
        system: MpvSystem,
    ): VideoEngine =
        MpvVideoEngine(
            networkHelper,
            devicePreferences.hardwareDecoding::get,
            File(directories.cache.toFile(), "mpv-shaders"),
            system,
        )

    /** The first player would otherwise wait, as it opens, until the system knows whether its GPU can render. */
    @Provides
    @IntoSet
    internal fun videoGpuCheckWarmup(system: MpvSystem): StartupWarmup = StartupWarmup { val _ = system.rendersOnGpu }

    @Provides
    internal fun playerPlatform(platform: DesktopVideoPlayerPlatform): VideoPlayerPlatform = platform

    @Provides
    internal fun clipPlatform(
        binder: ViewerSettingBinder,
        preferences: AnimePlayerPreferences,
        devicePreferences: AnimePlayerDevicePreferences,
        mediaControls: AnimePlayerMediaControls,
    ): AnimeClipPlatform = DesktopAnimeClipPlatform(
        PointerAnimeClipInput(binder, preferences),
        devicePreferences,
        ClipMediaControls(mediaControls),
    )
}
