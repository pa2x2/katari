package tachiyomi.domain.entry.service

import tachiyomi.domain.entry.model.Entry

/** How the titles of a merged entry relate, which decides how its chapters are listed, read and downloaded. */
enum class MergeKind {
    /** Copies of one story, such as translations or other sites: each chapter is listed and read once. */
    VERSIONS,

    /** Parts read one after another, such as seasons: each title's chapters follow the previous title's. */
    PARTS,
}

/** The kind the user picked for [this] merge's main title, or null while Katari guesses it. */
val Entry.chosenMergeKind: MergeKind?
    get() = when (chapterFlags and Entry.CHAPTER_MERGE_KIND_MASK) {
        Entry.CHAPTER_MERGE_VERSIONS -> MergeKind.VERSIONS
        Entry.CHAPTER_MERGE_PARTS -> MergeKind.PARTS
        else -> null
    }

/** [this] chapter flags with [kind] picked, or left to the guess when null. */
fun Long.withChosenMergeKind(kind: MergeKind?): Long {
    val flag = when (kind) {
        MergeKind.VERSIONS -> Entry.CHAPTER_MERGE_VERSIONS
        MergeKind.PARTS -> Entry.CHAPTER_MERGE_PARTS
        null -> 0L
    }
    return this and Entry.CHAPTER_MERGE_KIND_MASK.inv() or flag
}

/** Whether the user can pick [this] merge's kind: a merge its source supplies always lists the parts of one title. */
val Entry.canChooseMergeKind: Boolean
    get() = !mergedBySource

/**
 * How the titles of the merge [this] main title shows relate, [owners] being its titles. A merge its source supplies
 * holds parts; otherwise the user's pick applies, else titles from different sources are taken for versions of one
 * story and titles from one source for its parts. A single title reads like parts.
 */
fun Entry.mergeKind(owners: List<Entry>): MergeKind = when {
    owners.size <= 1 || !canChooseMergeKind -> MergeKind.PARTS
    else -> chosenMergeKind ?: guessedMergeKind(owners)
}

/** The kind Katari takes [owners] for when the user hasn't picked one. */
fun guessedMergeKind(owners: List<Entry>): MergeKind =
    if (owners.distinctBy(Entry::source).size > 1) MergeKind.VERSIONS else MergeKind.PARTS
