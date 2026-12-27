package app.katari.entry.interactions.anime.state

import eu.kanade.tachiyomi.source.entry.PlaybackMarker
import eu.kanade.tachiyomi.source.entry.PlaybackMarkerKind

/** An episode played out can stop a few frames before the duration its file names. */
internal const val PLAYED_OUT_MARGIN_MS = 1_000L

private const val LAST_PART_PERCENTAGE = 90L

// Credits last much the same in episodes of any length, about a minute and a half, but grow with a film
private const val UNKNOWN_CREDITS_MS = 2 * 60_000L
private const val UNKNOWN_FILM_CREDITS_PERCENTAGE = 8L
private const val SHORTEST_FILM_MS = 70 * 60_000L

/** Credits with more of the episode after them than this don't end it. */
private const val LONGEST_SCENE_AFTER_CREDITS_MS = 2 * 60_000L

/** Where the last tenth of an episode starts. Going on to the next one from there finishes it. */
internal fun lastPartMs(durationMs: Long): Long = durationMs * LAST_PART_PERCENTAGE / 100

/**
 * Where an episode [durationMs] long counts as watched: at the start of the closing credits among [markers], or once
 * credits over story are over. Without such credits it is about where they usually start, never before [lastPartMs].
 * Null while the duration is unknown.
 */
internal fun watchedMarkMs(durationMs: Long, markers: List<PlaybackMarker>): Long? {
    if (durationMs <= 0L) return null
    return creditsMarkMs(durationMs, markers) ?: maxOf(
        lastPartMs(durationMs),
        durationMs - when {
            durationMs < SHORTEST_FILM_MS -> UNKNOWN_CREDITS_MS
            else -> durationMs * UNKNOWN_FILM_CREDITS_PERCENTAGE / 100
        },
    )
}

/** The first credits after which only more credits, a preview and at most a short scene are left. */
private fun creditsMarkMs(durationMs: Long, markers: List<PlaybackMarker>): Long? = markers
    .filter { it.startMs < durationMs }
    .mapNotNull { marker ->
        when (marker.kind) {
            PlaybackMarkerKind.OUTRO -> marker.startMs
            PlaybackMarkerKind.MIXED_OUTRO -> marker.endMs.coerceAtMost(durationMs - PLAYED_OUT_MARGIN_MS)
            else -> null
        }
    }
    .sorted()
    .firstOrNull { markMs ->
        val withoutStoryMs = markers
            .filter { it.startMs >= markMs && it.kind in KindsWithoutStory }
            .sumOf { (it.endMs.coerceAtMost(durationMs) - it.startMs).coerceAtLeast(0L) }
        durationMs - markMs - withoutStoryMs <= LONGEST_SCENE_AFTER_CREDITS_MS
    }

private val KindsWithoutStory = setOf(PlaybackMarkerKind.OUTRO, PlaybackMarkerKind.PREVIEW)
