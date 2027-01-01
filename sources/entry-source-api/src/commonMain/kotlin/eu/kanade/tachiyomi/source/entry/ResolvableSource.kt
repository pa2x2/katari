package eu.kanade.tachiyomi.source.entry

/**
 * Classification of a URI resolved by a [ResolvableSource].
 */
sealed interface EntryUriType {
    /** URI identifies an entry details page. */
    data object Entry : EntryUriType

    /** URI identifies an openable child item. */
    data object Chapter : EntryUriType

    /** URI is not supported by this source. */
    data object Unknown : EntryUriType
}

/**
 * Optional capability for sources that may open an entry or chapter for a given URI.
 */
interface ResolvableSource : UnifiedSource {

    /**
     * Returns what the given URI may open, without a request.
     * Returns [EntryUriType.Unknown] if the source cannot resolve the URI.
     */
    fun getUriType(uri: String): EntryUriType

    /**
     * Returns the entry the URI opens, if possible: for a [EntryUriType.Chapter], the entry the chapter belongs to.
     */
    suspend fun getEntry(uri: String): SEntry?

    /**
     * Called if [getUriType] is [EntryUriType.Chapter].
     * Returns the corresponding chapter, if possible.
     */
    suspend fun getChapter(uri: String): SEntryChapter?

    /**
     * Called if [getUriType] isn't [EntryUriType.Unknown]. Returns what the URI opens, or null if it opens nothing.
     *
     * Asks [getEntry] and [getChapter] unless overridden, which suits a service that answers both at once or whose URIs
     * don't say whether they name a chapter. The host calls only this, so such a source can answer [getEntry] and
     * [getChapter] from it, and [getUriType] with either type.
     */
    suspend fun resolveUri(uri: String): ResolvedUri? {
        val entry = getEntry(uri) ?: return null
        val chapter = if (getUriType(uri) == EntryUriType.Chapter) getChapter(uri) else null
        return ResolvedUri(entry, chapter)
    }
}
