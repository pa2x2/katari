package app.katari.entry.interactions.manga.state

import kotlinx.serialization.json.JsonObject
import tachiyomi.domain.entry.model.EntryProgressKindTotals
import tachiyomi.domain.entry.model.EntryProgressLocator
import tachiyomi.domain.entry.model.EntryProgressState

internal const val MANGA_PROGRESS_LOCATOR_KIND = "page"

internal val EntryProgressState.pageIndex: Long
    get() = locator.takeIf { it.kind == MANGA_PROGRESS_LOCATOR_KIND }?.position ?: 0L

/** The page a chapter opens at: a read chapter starts over, as the page saved with it is its last. */
internal val EntryProgressState.resumePageIndex: Long
    get() = if (completed) 0L else pageIndex

internal val EntryProgressState.pageCount: Long
    get() = locator.takeIf { it.kind == MANGA_PROGRESS_LOCATOR_KIND }?.extent ?: 0L

internal val EntryProgressState.hasPartialMangaProgress: Boolean
    get() = !completed && pageIndex > 0L

internal val EntryProgressState.lastReadAt: Long
    get() = maxOf(locatorUpdatedAt, completionUpdatedAt)

internal val EntryProgressKindTotals.maxPageIndex: Long
    get() = maxPosition.takeIf { locatorKind == MANGA_PROGRESS_LOCATOR_KIND } ?: 0L

internal val EntryProgressKindTotals.lastReadAt: Long
    get() = maxOf(lastLocatorUpdatedAt, lastCompletionUpdatedAt)

internal fun mangaProgressState(
    entryId: Long,
    chapterId: Long,
    resourceKey: String,
    pageIndex: Long?,
    pageCount: Long?,
    completed: Boolean,
    locatorUpdatedAt: Long,
    completionUpdatedAt: Long,
): EntryProgressState {
    val safePageIndex = pageIndex?.coerceAtLeast(0L)
    val safePageCount = pageCount?.takeIf { it > 0L }
    return EntryProgressState(
        entryId = entryId,
        chapterId = chapterId,
        resourceKey = resourceKey,
        locator = EntryProgressLocator(
            kind = MANGA_PROGRESS_LOCATOR_KIND,
            position = safePageIndex,
            extent = safePageCount,
            progression = if (safePageIndex != null && safePageCount != null) {
                if (safePageCount == 1L) {
                    1.0
                } else {
                    (safePageIndex.toDouble() / (safePageCount - 1L).toDouble()).coerceIn(0.0, 1.0)
                }
            } else {
                null
            },
            extensions = JsonObject(emptyMap()),
        ),
        completed = completed,
        locatorUpdatedAt = locatorUpdatedAt.coerceAtLeast(0L),
        completionUpdatedAt = completionUpdatedAt.coerceAtLeast(0L),
    )
}
