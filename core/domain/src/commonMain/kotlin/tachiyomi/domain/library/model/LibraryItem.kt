package tachiyomi.domain.library.model

import eu.kanade.tachiyomi.source.entry.EntryItemOrientation
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.service.EntryLibraryContinueTarget
import tachiyomi.domain.entry.service.EntryLibraryProgressResolution
import tachiyomi.domain.entry.service.EntryLibraryProgressSummary
import tachiyomi.domain.entry.service.mergedTitleCount

/**
 * Unified library item. A single data class wraps an [Entry] plus progress and
 * sort metadata.
 */
data class LibraryItem(
    val entry: Entry,
    val categories: List<Long>,
    /** Distinct sources of the members, in member order; one entry for an unmerged item. */
    val sources: List<LibraryItemSource>,
    val sourceItemOrientation: EntryItemOrientation,
    val isLocal: Boolean,
    val isMerged: Boolean,
    val memberEntryIds: List<LibraryItemKey>,
    val memberEntries: List<Entry>,
    val progressSummary: EntryLibraryProgressResolution,
    val latestUpload: Long,
    val downloadCount: Int,
    /** Whether files are here that open like downloads without counting as any, such as those the person added. */
    val keepsFiles: Boolean = false,
    /** Every source its entries are from is turned off, so the library leaves the title out and only counts it. */
    val isHidden: Boolean = false,
) {
    val key: LibraryItemKey
        get() = LibraryItemKey(entry.type, entry.id)

    /** Whether the title is always one chapter; merged with others it is a series. */
    val isSingleTitle: Boolean
        get() = entry.singleChapter && !isMerged

    /** How many titles a merged item holds; 1 for a title on its own. */
    val titleCount: Int
        get() = if (isMerged) entry.mergedTitleCount(memberEntries.size) else 1

    val sourceId: Long
        get() = entry.source

    val sourceIds: Set<Long>
        get() = sources.mapTo(mutableSetOf(), LibraryItemSource::id)

    val isMultiSource: Boolean
        get() = sources.size > 1

    /** Distinct non-blank languages of the members, their own where their source says one, else the source's. */
    val languages: List<String>
        get() = memberEntries
            .mapNotNull { member -> sources.find { it.id == member.source }?.let { member.language ?: it.language } }
            .filter(String::isNotBlank)
            .distinct()

    val title: String
        get() = entry.displayTitle

    val cover: String?
        get() = entry.thumbnailUrl

    val favorite: Boolean
        get() = entry.favorite

    val isPinned: Boolean
        get() = memberEntries.any(Entry::libraryPinned)

    val dateAdded: Long
        get() = entry.dateAdded

    val availableProgressSummary: EntryLibraryProgressSummary?
        get() = (progressSummary as? EntryLibraryProgressResolution.Available)?.summary

    val hasProgressSummary: Boolean
        get() = availableProgressSummary != null

    val totalCount: Long?
        get() = availableProgressSummary?.totalCount

    val consumedCount: Long?
        get() = availableProgressSummary?.consumedCount

    val unconsumedCount: Long?
        get() = availableProgressSummary?.unconsumedCount

    val hasStarted: Boolean?
        get() = availableProgressSummary?.hasStarted

    val hasBookmarks: Boolean?
        get() = availableProgressSummary?.bookmarkCount?.let { it > 0 }

    val hasInProgress: Boolean
        get() = availableProgressSummary?.inProgressItemId != null

    val progressFraction: Float?
        get() = availableProgressSummary?.inProgressFraction

    val lastRead: Long?
        get() = availableProgressSummary?.lastRead

    val canContinue: Boolean
        get() = availableProgressSummary?.continueTarget == EntryLibraryContinueTarget.Available
}

data class LibraryItemSource(
    val id: Long,
    val name: String,
    val language: String,
)
