package eu.kanade.tachiyomi.ui.video.player

import app.katari.entry.interactions.anime.state.animeProgressState
import app.katari.entry.interactions.anime.state.positionMs
import app.katari.entry.interactions.anime.state.watchedMarkMs
import app.katari.entry.interactions.media.session.EntryMediaSessionActivity
import app.katari.entry.interactions.media.session.EntryMediaSessionActivitySession
import eu.kanade.tachiyomi.source.entry.PlaybackMarker
import tachiyomi.domain.entry.model.EntryProgressState

internal class VideoPlaybackSession(
    private val entryId: Long,
    private val chapterId: Long,
    private val resourceKey: String,
    private val activitySession: EntryMediaSessionActivitySession = EntryMediaSessionActivitySession(),
    private val now: () -> Long = System::currentTimeMillis,
) {

    private var savedPositionMs: Long = 0L
    private var savedCompleted: Boolean = false

    fun restore(state: EntryProgressState?) {
        savedPositionMs = state?.positionMs ?: 0L
        savedCompleted = state?.completed ?: false
    }

    fun restore(positionMs: Long) {
        savedPositionMs = positionMs.coerceAtLeast(0L)
    }

    /** [markers] are the episode's known so far, whose credits decide where it counts as watched. */
    fun snapshot(
        positionMs: Long,
        durationMs: Long,
        markers: List<PlaybackMarker>,
        activeDurationMs: Long = 0L,
    ): Snapshot {
        val safePositionMs = positionMs.coerceAtLeast(0L)
        val safeDurationMs = durationMs.coerceAtLeast(0L)
        val watchedMarkMs = watchedMarkMs(safeDurationMs, markers)
        // Watching a finished episode again keeps it watched, as re-reading keeps a chapter read.
        // Leaving the mark's time alone tells its new place from an old one, see isWatchedAgain.
        val completed = savedCompleted || (watchedMarkMs != null && safePositionMs >= watchedMarkMs)
        val completedNow = completed && !savedCompleted
        val timestamp = now()
        // Completion that didn't change here is left to whatever the row holds, which another device may have changed
        val completionUpdatedAt = if (completed != savedCompleted) timestamp else 0L

        savedPositionMs = safePositionMs
        savedCompleted = completed

        return Snapshot(
            progressState = animeProgressState(
                entryId = entryId,
                chapterId = chapterId,
                resourceKey = resourceKey,
                positionMs = safePositionMs,
                durationMs = safeDurationMs,
                completed = completed,
                locatorUpdatedAt = timestamp,
                completionUpdatedAt = completionUpdatedAt,
                watchedMarkMs = watchedMarkMs,
            ),
            activity = activeDurationMs.takeIf { it > 0L }?.let { activitySession.record(it, timestamp) },
            completedNow = completedNow,
        )
    }

    data class Snapshot(
        val progressState: EntryProgressState,
        val activity: EntryMediaSessionActivity?,
        val completedNow: Boolean,
    )
}
