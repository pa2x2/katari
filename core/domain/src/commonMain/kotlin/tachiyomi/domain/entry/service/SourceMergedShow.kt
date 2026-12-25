package tachiyomi.domain.entry.service

import tachiyomi.domain.entry.model.Entry

/*
 * A show its source splits into seasons is stored as the main title of their merge, so it is one of the merge's members,
 * but its seasons hold every chapter.
 */

/** Whether [memberId] is [this] merged entry's own show rather than one of the titles it holds. */
fun Entry.isSourceMergedShow(memberId: Long): Boolean = mergedBySource && id == memberId

/** How many titles [this] merged entry holds, [memberCount] being its members. */
fun Entry.mergedTitleCount(memberCount: Int): Int = if (mergedBySource) memberCount - 1 else memberCount
