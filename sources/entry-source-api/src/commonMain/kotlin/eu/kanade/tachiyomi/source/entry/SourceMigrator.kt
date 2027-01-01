package eu.kanade.tachiyomi.source.entry

/**
 * A step that moves library entries into the extension's source with [sourceId], for a service that changed its
 * addresses or sources that became one.
 *
 * The app remembers the highest [version] each entry went through and offers the entry to every migrator with a higher
 * one, in ascending order, so a migrator sees entries as the earlier ones left them. Entries that come back from a
 * backup are offered again, so return `null` for an entry already in its current shape.
 *
 * A published migrator must never change, since entries that went through it aren't offered to it again. Correct or
 * extend it with a new migrator of a higher [version].
 *
 * @see SourceMigrators
 */
interface SourceMigrator {

    /** Starts at 1 and grows with every migrator the extension adds, across all of its sources. */
    val version: Int

    /** ID of the extension's source the entries move into. Its own entries are always offered. */
    val sourceId: Long

    /**
     * IDs of other sources whose entries move into the source with [sourceId], such as ones the extension no longer
     * has. The app leaves out sources that another installed extension provides.
     */
    val fromSourceIds: Set<Long>
        get() = emptySet()

    /**
     * Returns, for each of [entries] in the same order, the entry it becomes in the source with [sourceId], or `null`
     * to leave it as it is. Of the returned entry only [SEntry.url] is required.
     *
     * Entries that become the same one, or one already in the library, are joined: a chapter read in any of them stays
     * read, and their categories are combined. When this throws, the entries stay as they are and are offered again
     * the next time the app starts.
     */
    suspend fun migrate(entries: List<Entry>): List<SEntry?>

    /** A library entry offered to [migrate], from the migrator's own source or one of its [fromSourceIds]. */
    class Entry(val sourceId: Long, val entry: SEntry)
}
