package eu.kanade.tachiyomi.ui.browse.feed

import eu.kanade.domain.source.feed.FeedItemKey
import eu.kanade.domain.source.feed.SourceFeedState
import eu.kanade.domain.source.model.FeedItemRef
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Follows the position another device moves a feed to. The feed's stored position changes for two reasons: this
 * device saved where the reader is, or sync wrote where they went on another device. The second is reached
 * ([reach]) and shown ([moveTo]) once the person has left the feeds alone ([FeedUse.awaitIdle]), or at once when the
 * feed opens on it. Until the reader then uses the feeds, the feed's own moves (its restore, items loading above) are
 * not theirs and aren't saved, so they don't send the other device back. A position the feed no longer lists here
 * is announced ([notFound]) once and remembered ([missed]), so opening the feed doesn't look for it again.
 */
internal class FeedPositionElsewhere(
    private val scope: CoroutineScope,
    private val use: FeedUse,
    /** Loads the feed until its timeline holds the item, looking as deep as the index the moving device gave it. */
    private val reach: suspend (FeedItemKey, Int?) -> FeedReach,
    private val moveTo: (FeedItemRef) -> Unit,
    /** The place another device moved to wasn't reached. */
    private val notFound: () -> Unit,
    /** Stores that the feed doesn't list the item, as [SourceFeedState.positionMissed]. */
    private val missed: suspend (FeedItemKey) -> Unit,
) {
    // The items this device saved as the position lately: a saved position read back after a newer one was saved is
    // still its own.
    private val saved = ArrayDeque<FeedItemRef?>()

    // The item the stored position names, as last read; the same one read again as it resolves is no news.
    @Volatile
    private var storedKey: FeedItemKey? = null

    // When another device last moved the position, or the feed last moved there ([FeedUse.now]).
    @Volatile
    private var movedAt: Long? = null
    private var following: Job? = null

    // The position a failed page kept from being reached, until it is looked for again, the reader moves or it changes
    @Volatile
    private var unreached: FeedItemKey? = null

    /**
     * The feed opened with [stored] and [loaded] in its timeline; true when it goes to a position the timeline doesn't
     * hold yet, which it then loads instead of what it loads when opened.
     */
    fun opened(stored: SourceFeedState, loaded: List<FeedItemRef>): Boolean {
        val position = stored.position
        storedKey = position?.key
        if (position == null || stored.positionMissed || position.ref in loaded) return false
        // Opening the feed is no use of it: it goes straight to where the person was on another device.
        follow(position.key, stored.positionIndex, waitForIdle = false)
        return true
    }

    /**
     * The person is back at the feed, which has [stored] and [loaded] in its timeline; true when it looks again for a
     * position it couldn't reach before and doesn't hold yet, which loads what is new too.
     */
    fun visitedAgain(stored: SourceFeedState, loaded: List<FeedItemRef>): Boolean {
        val position = stored.position
        if (position == null || position.key != unreached) return false
        follow(position.key, stored.positionIndex, waitForIdle = false)
        return position.ref !in loaded
    }

    /** The feed's state as sync or this device last wrote it. */
    fun stored(state: SourceFeedState) {
        val position = state.position
        if (position?.key == storedKey) return
        storedKey = position?.key
        unreached = null
        // Cleared, as for a preset that now lists something else: the reader stays where they are.
        if (position == null || state.positionMissed) return
        if (position.ref != null && synchronized(saved) { position.ref in saved }) return
        follow(position.key, state.positionIndex, waitForIdle = true)
    }

    /**
     * Whether the feed showing a new first item is the reader's move, which is then saved ([saving]): any move once
     * they used the feeds after another device moved them. Their move gives a position still on its way no room.
     */
    fun readerMoved(): Boolean {
        val moved = movedAt
        if (moved != null && !use.usedSince(moved)) return false
        readerChose()
        return true
    }

    /** The reader picked where the feed is, as by undoing a move another device made; their next moves are theirs. */
    fun readerChose() {
        movedAt = null
        unreached = null
        following?.cancel()
    }

    /** This device saves [item] as the position. */
    fun saving(item: FeedItemRef?) {
        synchronized(saved) {
            saved.addLast(item)
            if (saved.size > SAVED_KEPT) saved.removeFirst()
        }
    }

    private fun follow(key: FeedItemKey, index: Int?, waitForIdle: Boolean) {
        movedAt = use.now()
        unreached = null
        following?.cancel()
        following = scope.launch {
            if (waitForIdle) use.awaitIdle()
            when (val reached = reach(key, index)) {
                is FeedReach.Reached -> {
                    movedAt = use.now()
                    moveTo(reached.item)
                }
                FeedReach.Gone -> {
                    missed(key)
                    notFound()
                }
                // The feed shows what failed, and looks again at the next visit
                FeedReach.Failed -> {
                    unreached = key
                    notFound()
                }
            }
        }
    }

    private companion object {
        const val SAVED_KEPT = 16
    }
}

/** How looking for a position another device moved to ended. */
internal sealed interface FeedReach {
    data class Reached(val item: FeedItemRef) : FeedReach

    /** The feed loaded as deep as the item could be without it. */
    data object Gone : FeedReach

    /** A page failed to load before the item was reached. */
    data object Failed : FeedReach
}
