package app.katari.entry.interactions.anime.runtime

import android.app.Application
import app.katari.entry.interactions.runtime.EntryPlayerCache
import app.katari.entry.interactions.settings.AnimePlayerDevicePreferences
import app.katari.video.engine.mpv.MpvVideoEngine
import app.katari.video.engine.mpv.addon.MpvAddon
import app.katari.video.engine.spi.VideoEngine
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.IntoSet
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import eu.kanade.tachiyomi.network.NetworkHelper
import eu.kanade.tachiyomi.ui.video.player.engine.exoplayer.ExoPlayerMediaCache
import eu.kanade.tachiyomi.ui.video.player.engine.exoplayer.ExoPlayerVideoEngine

/** Android's engines: the built-in one, ExoPlayer, with the playback cache it fills, and mpv on its add-on. */
@ContributesTo(AppScope::class)
@BindingContainer
object AnimeVideoEngineBindings {
    @Provides
    @SingleIn(AppScope::class)
    internal fun mediaCache(application: Application): ExoPlayerMediaCache = ExoPlayerMediaCache(application)

    @Provides
    @IntoSet
    internal fun playerCache(cache: ExoPlayerMediaCache): EntryPlayerCache = cache

    @Provides
    @SingleIn(AppScope::class)
    internal fun videoEngine(
        application: Application,
        networkHelper: NetworkHelper,
        mediaCache: ExoPlayerMediaCache,
        devicePreferences: AnimePlayerDevicePreferences,
    ): VideoEngine = ExoPlayerVideoEngine(
        application,
        networkHelper,
        mediaCache,
        devicePreferences.hardwareDecoding::get,
    )

    @Provides
    @SingleIn(AppScope::class)
    internal fun mpvEngine(
        application: Application,
        addon: MpvAddon,
        networkHelper: NetworkHelper,
        devicePreferences: AnimePlayerDevicePreferences,
    ): MpvVideoEngine = MpvVideoEngine(application, addon, networkHelper, devicePreferences.hardwareDecoding::get)
}
