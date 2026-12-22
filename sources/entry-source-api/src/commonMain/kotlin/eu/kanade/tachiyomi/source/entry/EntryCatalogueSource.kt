package eu.kanade.tachiyomi.source.entry

/**
 * A [UnifiedSource] that participates in catalogue browsing.
 *
 * This is distinct from legacy compatibility source contracts.
 */
interface EntryCatalogueSource : UnifiedSource {

    /**
     * The language of the source's content as a BCP 47 tag, such as `"en"`, `"pt-BR"` or `"zh-Hant"`; `"mul"` for a
     * source in several languages, or `"und"` for one whose language isn't known or whose content has no text. The
     * older `"all"` and `"other"` mean the same as these two.
     *
     * A source in several languages can also say which one each series and chapter is in; see [SEntry.language] and
     * [SEntryChapter.language].
     */
    val lang: String

    /**
     * Whether the source has support for latest updates.
     */
    val supportsLatest: Boolean

    /**
     * Whether a text query is searched together with the filters. False for a source whose search box, like many
     * sites', ignores them; Katari then shows the filters as unused while a query is typed.
     */
    val textSearchUsesFilters: Boolean
        get() = true
}
