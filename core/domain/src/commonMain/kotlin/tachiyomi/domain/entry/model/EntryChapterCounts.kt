package tachiyomi.domain.entry.model

/** An entry's chapters as the library counts them: without its excluded scanlators, hidden languages and locked ones. */
data class EntryChapterCounts(
    val total: Long,
    val read: Long,
    val bookmarked: Long,
    /** The newest [EntryChapter.dateUpload]; 0 when no chapter has one. */
    val latestUpload: Long,
) {
    companion object {
        val NONE = EntryChapterCounts(total = 0, read = 0, bookmarked = 0, latestUpload = 0)
    }
}
