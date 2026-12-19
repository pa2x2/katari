package eu.kanade.tachiyomi.ui.browse.feed.timeline

import eu.kanade.domain.source.model.FeedItemRef
import eu.kanade.domain.source.model.SourceFeedGap
import eu.kanade.domain.source.model.SourceFeedTimeline
import eu.kanade.tachiyomi.ui.browse.feed.FeedViewModel

/**
 * How a feed's pages are fetched and where they join its timeline, one way per kind of feed. [FeedViewModel] owns the
 * timeline, its saving and everything shown around it, and runs one of these calls at a time.
 */
internal interface FeedPages<T : Any> {

    /**
     * Brings in the newest items and returns those it put above where they were, newest first. Throws when it
     * loaded nothing; a failure after that is left in the state it shows in.
     */
    suspend fun refresh(timeline: FeedTimelineEditor<T>): List<FeedItemRef>

    /** Loads items below the last one, while there are more. */
    suspend fun append(timeline: FeedTimelineEditor<T>)

    /**
     * Loads the items missing in [gap], counting [pagesLoaded] pages already loaded for it, and returns those it
     * added.
     */
    suspend fun fillGap(timeline: FeedTimelineEditor<T>, gap: SourceFeedGap, pagesLoaded: Int): List<FeedItemRef>
}

/** The feed a [FeedPages] call loads into. */
internal interface FeedTimelineEditor<T : Any> {
    val state: FeedViewModel.State

    /**
     * Applies [edit] to the current timeline and [andState] to the resulting state in one atomic update, then saves
     * the timeline. Both run again if the state changed in between, so they must not have side effects.
     */
    @IgnorableReturnValue
    suspend fun edit(
        edit: (SourceFeedTimeline) -> TimelineUpdate,
        andState: (FeedViewModel.State, TimelineUpdate) -> FeedViewModel.State = { edited, _ -> edited },
    ): TimelineUpdate

    fun update(change: (FeedViewModel.State) -> FeedViewModel.State)

    /** The refs of [items] the feed shows, which are kept for the rows to show at once. */
    fun accept(items: List<T>): List<FeedItemRef>
}
