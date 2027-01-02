package app.katari.entry.interactions.anime.runtime

import android.content.Context
import app.katari.entry.interactions.anime.media.immersive.AndroidAnimeClipPlatform
import app.katari.entry.interactions.anime.media.immersive.AnimeClipPlatform
import app.katari.entry.interactions.player.AnimePlayerDestination
import app.katari.entry.interactions.player.AnimePlayerRequest
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import eu.kanade.tachiyomi.ui.video.player.VideoPlayerActivity
import eu.kanade.tachiyomi.ui.video.player.window.ActivityVideoPlayerPlatform
import eu.kanade.tachiyomi.ui.video.player.window.VideoPlayerPlatform

/** Android shows the player in an activity of its own, and works the immersive feed's clips by touch. */
@ContributesTo(AppScope::class)
@BindingContainer
object AnimePlayerActivityBindings {
    @Provides
    fun destination(): AnimePlayerDestination = VideoPlayerActivityDestination

    @Provides
    internal fun playerPlatform(platform: ActivityVideoPlayerPlatform): VideoPlayerPlatform = platform

    @Provides
    internal fun clipPlatform(): AnimeClipPlatform = AndroidAnimeClipPlatform
}

private object VideoPlayerActivityDestination : AnimePlayerDestination {
    override fun open(context: Context, request: AnimePlayerRequest) {
        context.startActivity(VideoPlayerActivity.newIntent(context, request))
    }
}
