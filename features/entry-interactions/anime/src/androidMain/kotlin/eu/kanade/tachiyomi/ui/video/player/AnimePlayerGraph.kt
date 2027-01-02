package eu.kanade.tachiyomi.ui.video.player

import app.katari.entry.interactions.player.AnimePlayer
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesTo

/** Graph entry point of the video player activity, which Android constructs. */
@ContributesTo(AppScope::class)
interface AnimePlayerGraph {
    val animePlayer: AnimePlayer
}
