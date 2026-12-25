package tachiyomi.domain.entry.model

/** A language some of an entry's chapters are in, as [EntryChapter.language] spells it. */
data class EntryLanguage(
    val language: String,
    val chapterCount: Int,
    /** Whether the entry leaves its chapters in this language out of its list, the counts and everything else. */
    val hidden: Boolean,
    /** Whether the person uses sources in it, which decides [hidden] until they choose for the entry themselves. */
    val turnedOn: Boolean,
)

/** The languages of the chapters of a series: of one entry, or of every title of a merged one. */
data class EntryLanguages(private val byEntry: Map<Long, List<EntryLanguage>>) {

    /** Each language once, the ones with the most chapters first. */
    val languages: List<EntryLanguage> = byEntry.values.flatten()
        .groupBy(EntryLanguage::language)
        .map { (language, inEntries) ->
            EntryLanguage(
                language = language,
                chapterCount = inEntries.sumOf(EntryLanguage::chapterCount),
                hidden = inEntries.all(EntryLanguage::hidden),
                turnedOn = inEntries.any(EntryLanguage::turnedOn),
            )
        }
        .sortedWith(compareByDescending(EntryLanguage::chapterCount).thenBy(EntryLanguage::language))

    val shown: List<String> = languages.filterNot(EntryLanguage::hidden).map(EntryLanguage::language)

    val hidden: Set<String> = languages.filter(EntryLanguage::hidden).mapTo(linkedSetOf(), EntryLanguage::language)

    /** Whether chapters in more than one language show, so each says which it is in. */
    val showsSeveral: Boolean
        get() = shown.size > 1

    /**
     * The languages hidden while the person hasn't chosen: in each entry the ones they use no sources in, or none when
     * it has nothing in the others. The database hides by the same rule (`hiddenEntryLanguages`).
     */
    val hiddenByDefault: Set<String> = languages.mapNotNullTo(linkedSetOf()) { language ->
        language.language.takeIf {
            byEntry.values.none { inEntry ->
                inEntry.any { it.language == language.language && !it.isHiddenByDefault(inEntry) }
            }
        }
    }

    private val hiddenByEntry: Map<Long, Set<String>> = byEntry.mapValues { (_, languages) ->
        languages.filter(EntryLanguage::hidden).mapTo(hashSetOf(), EntryLanguage::language)
    }

    fun hides(chapter: EntryChapter): Boolean =
        chapter.language != null && chapter.language in hiddenByEntry[chapter.entryId].orEmpty()

    private fun EntryLanguage.isHiddenByDefault(inEntry: List<EntryLanguage>): Boolean =
        !turnedOn && inEntry.any(EntryLanguage::turnedOn)

    companion object {
        val None = EntryLanguages(emptyMap())
    }
}
