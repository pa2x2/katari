package tachiyomi.domain.entry.service

import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.entry.model.EntryProgressState

/*
 * A title can list each chapter in several languages. Reading walks one copy of each: the one in the language being
 * read, or where that language lacks the chapter, the one in the language that has the most of them. A copy that
 * states no language belongs to all of them. Reading a chapter only another language has chooses nothing, so reading
 * goes back to its own language with the next chapter that language has.
 */

/** Whether [this] chapters are in more than one language, so each has to say which it is in. */
fun Collection<EntryChapter>.areInSeveralLanguages(): Boolean {
    val first = firstNotNullOfOrNull(EntryChapter::language) ?: return false
    return any { it.language != null && it.language != first }
}

/**
 * [this] chapters, in reading order, with each number of a title in one language: [readingLanguage] when it has the
 * number, else the language most chapters are in. Without one, the furthest chapter read tells it. Chapters without a
 * number can't be told to be copies, so those in other languages stay only before and after the chapters of the
 * language the title is read in.
 */
internal fun List<EntryChapter>.inOneLanguageEach(readingLanguage: String?): List<EntryChapter> {
    if (none { it.language != null }) return this
    val rank = languageRanks(readingLanguage ?: lastReadLanguage())
    if (rank.size <= 1) return this
    val left = hashSetOf<Long>()
    groupBy(EntryChapter::entryId).values.forEach { chapters ->
        val titleLanguage = chapters.mapNotNull(EntryChapter::language).minByOrNull(rank::getValue) ?: return@forEach
        val titleRange = chapters.indexOfFirst {
            it.language == titleLanguage
        }..chapters.indexOfLast { it.language == titleLanguage }
        val keyOf = chapters.versionKeys()
        val languageByKey = chapters.filter { it.language != null }
            .groupBy(keyOf)
            .mapValues { (_, copies) -> copies.mapNotNull(EntryChapter::language).minBy(rank::getValue) }
        chapters.forEachIndexed { index, chapter ->
            val language = chapter.language ?: return@forEachIndexed
            val key = keyOf(chapter)
            val other = if (key != null) {
                language != languageByKey[key]
            } else {
                language != titleLanguage && index in titleRange
            }
            if (other) left += chapter.id
        }
    }
    return filterNot { it.id in left }
}

/**
 * The [this] chapters done in another language than their own: their number is read, by [isRead], in a copy that
 * states a different language.
 */
fun List<EntryChapter>.readInAnotherLanguage(isRead: (EntryChapter) -> Boolean = EntryChapter::read): Set<Long> {
    if (languageRanks(null).size <= 1) return emptySet()
    val done = hashSetOf<Long>()
    groupBy(EntryChapter::entryId).values.forEach { chapters ->
        val keyOf = chapters.versionKeys()
        val (read, unread) = chapters.partition(isRead)
        val readKeys = read.filter { it.language != null }.mapNotNullTo(hashSetOf(), keyOf)
        unread.filter { it.language != null && keyOf(it) in readKeys }.mapTo(done, EntryChapter::id)
    }
    return done
}

/**
 * The language [this] chapters are being read in, those of title [memberId] when given: that of the copy last opened by
 * [progress], or else of the furthest one read, as when they were read elsewhere or marked. Null when none is read.
 */
internal fun List<EntryChapter>.lastReadLanguage(
    progress: List<EntryProgressState> = emptyList(),
    memberId: Long? = null,
): String? {
    val chapters = filter { it.language != null && (memberId == null || it.entryId == memberId) }
    if (chapters.isEmpty()) return null
    val openedAt = progress.filter { it.locatorUpdatedAt > 0 }.associate { it.chapterId to it.locatorUpdatedAt }
    fun lastRead(among: List<EntryChapter>): EntryChapter? =
        among.filter { it.id in openedAt }.maxByOrNull { openedAt.getValue(it.id) }
            ?: among.filter(EntryChapter::read).maxByOrNull(EntryChapter::chapterNumber)
    val chosenAmong = chapters.idsInSeveralLanguages()
    // When only chapters in one language were read, that language is the one being read
    return (lastRead(chapters.filter { it.id in chosenAmong }) ?: lastRead(chapters))?.language
}

/** The language a viewer showing [open] reads on in: [open]'s when other languages have the chapter too. */
internal fun List<EntryChapter>.languageReadOnFrom(
    open: EntryChapter,
    progress: List<EntryProgressState>,
    memberId: Long? = null,
): String? = open.language.takeIf { open.id in idsInSeveralLanguages() }
    ?: lastReadLanguage(progress, memberId)
    ?: open.language

/** The copies of [this] chapters that another language has too, where reading one chooses a language. */
private fun List<EntryChapter>.idsInSeveralLanguages(): Set<Long> {
    if (!areInSeveralLanguages()) return emptySet()
    return groupBy(EntryChapter::entryId).values.flatMapTo(hashSetOf()) { chapters ->
        val keyOf = chapters.versionKeys()
        chapters.groupBy(keyOf)
            .filter { (key, copies) -> key != null && copies.areInSeveralLanguages() }
            .values
            .flatten()
            .map(EntryChapter::id)
    }
}

private fun List<EntryChapter>.languageRanks(readingLanguage: String?): Map<String, Int> =
    mapNotNull(EntryChapter::language)
        .groupingBy { it }
        .eachCount()
        .entries
        .sortedWith(
            compareByDescending<Map.Entry<String, Int>> { it.key == readingLanguage }
                .thenByDescending { it.value }
                .thenBy { it.key },
        )
        .withIndex()
        .associate { (index, language) -> language.key to index }
