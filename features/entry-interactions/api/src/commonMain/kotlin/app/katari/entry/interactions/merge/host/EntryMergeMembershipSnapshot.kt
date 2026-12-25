package app.katari.entry.interactions.merge.host

/** Authoritative profile-scoped membership visible only across the Merge coordinator/host boundary. */
data class EntryMergeMembershipSnapshot(
    val profileId: Long,
    val targetEntryId: Long,
    val orderedEntryIds: List<Long>,
    /**
     * The title that was the main one first, while the main title holds what the merged entry keeps (its name, notes and
     * settings) and this one holds the main title's own. Null while the main title holds its own. The host decides it
     * for the merges it writes, so a snapshot that asks for a merge leaves it out.
     */
    val swappedEntryId: Long? = null,
) {
    init {
        require(orderedEntryIds.size >= 2) { "A Merge membership snapshot requires at least two Entries" }
        require(orderedEntryIds.distinct().size == orderedEntryIds.size) {
            "A Merge membership snapshot cannot contain duplicate Entries"
        }
        require(targetEntryId in orderedEntryIds) { "The Merge target must be present in its membership snapshot" }
    }
}
