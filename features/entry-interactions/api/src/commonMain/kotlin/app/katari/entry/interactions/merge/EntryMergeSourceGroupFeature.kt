package app.katari.entry.interactions.merge

import tachiyomi.domain.entry.model.Entry

/**
 * Keeps the merge of an entry merged by its source in step with the source.
 *
 * The root and every member the source lists are locked; members a user adds, and members the source stopped
 * listing, stay as they are.
 */
interface EntryMergeSourceGroupFeature {
    /**
     * Applies what [root]'s source listed as its members, in source order. A listed title in another source's merge
     * moves here; one in a merge a user made stays there. Members the source no longer lists stay, unlocked, in the
     * merge of a merged entry in the Library until a user removes them, and leave the merge of one outside it. Each
     * member is titled as [listed] names it, the name its source listed it under.
     */
    suspend fun sync(root: Entry, listed: List<Entry>): EntryMergeSourceGroupResult
}

sealed interface EntryMergeSourceGroupResult {
    /** [joinedEntryIds] are the members that weren't in the merge before, such as a newly listed season. */
    data class Applied(val joinedEntryIds: Set<Long>) : EntryMergeSourceGroupResult
    data object Conflict : EntryMergeSourceGroupResult
    data class OperationalFailure(val retryable: Boolean) : EntryMergeSourceGroupResult
}
