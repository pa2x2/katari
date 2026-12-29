package app.katari.entry.interactions.anime.state

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.longOrNull
import tachiyomi.domain.entry.model.EntryProgressKindTotals
import tachiyomi.domain.entry.model.EntryProgressLocator
import tachiyomi.domain.entry.model.EntryProgressState

internal const val ANIME_PROGRESS_LOCATOR_KIND = "time"

private const val WATCHED_MARK_KEY = "app.katari.anime.watchedMark"

internal val EntryProgressState.positionMs: Long
    get() = locator.takeIf { it.kind == ANIME_PROGRESS_LOCATOR_KIND }?.position ?: 0L

/** Where the feed's clip of the episode starts: a watched one starts over. The player goes on from [placeIn]. */
internal val EntryProgressState.resumePositionMs: Long
    get() = if (completed) 0L else positionMs

/**
 * Where the player goes on with the episode, 0 for its start. One left near its end counts as watched already, yet
 * keeps its place until it plays out or another episode of the series, whose saved states are [series], begins.
 */
internal fun EntryProgressState.placeIn(series: Collection<EntryProgressState>): Long = when {
    !completed || isWatchedAgain -> positionMs
    !isPastWatchedMark || positionMs > durationMs - PLAYED_OUT_MARGIN_MS -> 0L
    series.any { it.chapterId != chapterId && it.positionMs > 0L && it.locatorUpdatedAt > locatorUpdatedAt } -> 0L
    else -> positionMs
}

/**
 * Whether a watched episode was begun again and left on the way. Its place is saved later than its watched mark, while
 * an episode left halfway and then marked as watched by hand has an older one.
 */
internal val EntryProgressState.isWatchedAgain: Boolean
    get() = completed && positionMs > 0L && durationMs > 0L && !isPastWatchedMark &&
        locatorUpdatedAt > completionUpdatedAt

/**
 * Whether the place is where the episode already counts as watched. The mark saved with the place decides, as the
 * credits it goes by are known only while the episode plays. Places from before it was saved were marked at [lastPartMs].
 */
private val EntryProgressState.isPastWatchedMark: Boolean
    get() {
        val markMs = (locator.extensions[WATCHED_MARK_KEY] as? JsonPrimitive)?.longOrNull ?: lastPartMs(durationMs)
        return durationMs > 0L && positionMs >= markMs
    }

internal val EntryProgressState.durationMs: Long
    get() = locator.takeIf { it.kind == ANIME_PROGRESS_LOCATOR_KIND }?.extent ?: 0L

internal val EntryProgressState.hasPartialAnimeProgress: Boolean
    get() = !completed && positionMs > 0L

internal val EntryProgressState.lastWatchedAt: Long
    get() = maxOf(locatorUpdatedAt, completionUpdatedAt)

internal val EntryProgressKindTotals.maxPositionMs: Long
    get() = maxPosition.takeIf { locatorKind == ANIME_PROGRESS_LOCATOR_KIND } ?: 0L

internal val EntryProgressKindTotals.lastWatchedAt: Long
    get() = maxOf(lastLocatorUpdatedAt, lastCompletionUpdatedAt)

/** [watchedMarkMs] is where the episode counts as watched, null when that isn't known. */
internal fun animeProgressState(
    entryId: Long,
    chapterId: Long,
    resourceKey: String,
    positionMs: Long,
    durationMs: Long,
    completed: Boolean,
    locatorUpdatedAt: Long,
    completionUpdatedAt: Long,
    watchedMarkMs: Long? = null,
): EntryProgressState {
    val safePosition = positionMs.coerceAtLeast(0L)
    val safeDuration = durationMs.takeIf { it > 0L }
    return EntryProgressState(
        entryId = entryId,
        chapterId = chapterId,
        resourceKey = resourceKey,
        locator = EntryProgressLocator(
            kind = ANIME_PROGRESS_LOCATOR_KIND,
            position = safePosition,
            extent = safeDuration,
            progression = safeDuration?.let { (safePosition.toDouble() / it.toDouble()).coerceIn(0.0, 1.0) },
            extensions = JsonObject(
                watchedMarkMs?.let { mapOf(WATCHED_MARK_KEY to JsonPrimitive(it)) }.orEmpty(),
            ),
        ),
        completed = completed,
        locatorUpdatedAt = locatorUpdatedAt.coerceAtLeast(0L),
        completionUpdatedAt = completionUpdatedAt.coerceAtLeast(0L),
    )
}
