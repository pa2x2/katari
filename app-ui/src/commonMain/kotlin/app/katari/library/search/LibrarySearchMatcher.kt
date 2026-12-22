package app.katari.library.search

import app.katari.domain.library.model.search.AndNode
import app.katari.domain.library.model.search.ComparisonField
import app.katari.domain.library.model.search.ComparisonQueryNode
import app.katari.domain.library.model.search.EmptyQueryNode
import app.katari.domain.library.model.search.EntryField
import app.katari.domain.library.model.search.ExactEntryIdQueryNode
import app.katari.domain.library.model.search.ExactSourceQueryNode
import app.katari.domain.library.model.search.FieldQueryNode
import app.katari.domain.library.model.search.GeneralQueryNode
import app.katari.domain.library.model.search.NotNode
import app.katari.domain.library.model.search.OrNode
import app.katari.domain.library.model.search.QueryNode
import eu.kanade.tachiyomi.source.entry.EntryFact
import eu.kanade.tachiyomi.util.system.LocaleHelper
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.toLocalDateTime
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.library.model.LibraryItem
import tachiyomi.domain.library.model.LibraryItemSource
import tachiyomi.domain.source.identity.LOCAL_SOURCE_ID
import kotlin.math.abs
import kotlin.time.Instant

internal class LibrarySearchMatcher(
    query: String,
    private val categoryNamesById: Map<Long, String>,
) {
    private val root = QueryNode.from(query)
    private val languageNames = HashMap<String, String?>()

    fun matches(item: LibraryItem): Boolean = root.matches(item)

    private fun QueryNode.matches(item: LibraryItem): Boolean {
        return when (this) {
            is AndNode -> matchesAll(children, item)
            is OrNode -> children.any { it.matches(item) }
            is NotNode -> !child.matches(item)
            is EmptyQueryNode -> true
            is GeneralQueryNode -> matches(item)
            is ExactEntryIdQueryNode -> item.entry.id == value.toLongOrNull()
            is ExactSourceQueryNode -> matchesExactSource(item)
            is FieldQueryNode -> matches(item)
            is ComparisonQueryNode -> matches(item)
        }
    }

    /**
     * Source and language terms of one group describe a single title: "source:A language:ja" matches a merged
     * entry only when one of its titles comes from A in Japanese, not when A and Japanese belong to different titles.
     */
    private fun matchesAll(children: List<QueryNode>, item: LibraryItem): Boolean {
        val (sourceTerms, otherTerms) = children.partition { it is FieldQueryNode && it.describesOneSource }
        return otherTerms.all { it.matches(item) } &&
            (
                sourceTerms.isEmpty() ||
                    item.sources.any { source ->
                        sourceTerms.all { (it as FieldQueryNode).matchesSource(item, source) }
                    }
                )
    }

    private val FieldQueryNode.describesOneSource: Boolean
        get() = !negated && field in SOURCE_FIELDS

    private fun GeneralQueryNode.matches(item: LibraryItem): Boolean {
        val categoryNames = item.categories.mapNotNull(categoryNamesById::get)
        val match = item.memberEntries.any { entry ->
            val credits = listOfNotNull(entry.author, entry.artist, entry.description)
            val facts = entry.facts.map(EntryFact::value)
            (entry.allTitles + credits + entry.genre.orEmpty() + facts).any { it.contains(value, ignoreCase = true) } ||
                entry.originalLanguage?.let(::languageName).equals(value, ignoreCase = true)
        } ||
            (item.sources.map(LibraryItemSource::name) + categoryNames).any { it.contains(value, ignoreCase = true) }
        return if (negated) !match else match
    }

    private fun ExactSourceQueryNode.matchesExactSource(item: LibraryItem): Boolean {
        return when {
            value.equals(LOCAL_SOURCE_ID_ALIAS, ignoreCase = true) -> item.sources.singleOrNull()?.id == LOCAL_SOURCE_ID
            value.equals(MULTI_SOURCE_ID_ALIAS, ignoreCase = true) -> item.isMultiSource
            else -> value.toLongOrNull() in item.sourceIds
        }
    }

    private fun FieldQueryNode.matches(item: LibraryItem): Boolean {
        val members = item.memberEntries
        val match = when (field) {
            EntryField.TITLE -> matchText(members.flatMap(Entry::allTitles))
            EntryField.AUTHOR -> matchText(members.map(Entry::author))
            EntryField.ARTIST -> matchText(members.map(Entry::artist))
            EntryField.DESCRIPTION -> matchText(members.map(Entry::description))
            EntryField.GENRE -> matchText(members.flatMap { it.genre.orEmpty() })
            EntryField.NOTES -> matchText(members.map(Entry::notes))
            EntryField.ORIGINAL_LANGUAGE -> matchText(
                members.flatMap { listOf(it.originalLanguage, it.originalLanguage?.let(::languageName)) },
            )
            EntryField.LANGUAGE, EntryField.SOURCE, EntryField.SOURCE_ID -> item.sources.any { matchesSource(item, it) }
        }

        return if (negated) !match else match
    }

    private fun FieldQueryNode.matchesSource(item: LibraryItem, source: LibraryItemSource): Boolean {
        return when (field) {
            EntryField.LANGUAGE -> {
                val seriesLanguages = item.memberEntries.filter { it.source == source.id }.map(Entry::language)
                matchText(seriesLanguages + source.language.takeIf(String::isNotBlank))
            }
            EntryField.SOURCE -> {
                matchText(listOf(source.name)) ||
                    (value.equals(LOCAL_SOURCE_ID_ALIAS, ignoreCase = true) && source.id == LOCAL_SOURCE_ID) ||
                    (value.equals(MULTI_SOURCE_ID_ALIAS, ignoreCase = true) && item.isMultiSource)
            }
            EntryField.SOURCE_ID -> value.toLongOrNull() == source.id
            else -> error("$field does not describe a source")
        }
    }

    private fun FieldQueryNode.matchText(values: List<String?>): Boolean {
        return if (value.isEmpty()) {
            values.all { it.isNullOrEmpty() }
        } else {
            values.any { it?.contains(value, ignoreCase = true) == true }
        }
    }

    private fun ComparisonQueryNode.matches(item: LibraryItem): Boolean {
        val entry = item.entry

        fun compareDates(timestamp: Long): Boolean? {
            val inputDate = runCatching { LocalDate.parse(value) }.getOrNull() ?: return null
            val entryDate = Instant.fromEpochMilliseconds(timestamp)
                .toLocalDateTime(TimeZoneContext.System.currentTimeZone())
                .date
            return queryComparator.apply(entryDate, inputDate)
        }

        val match = when (field) {
            ComparisonField.ID -> value.toLongOrNull()?.let { queryComparator.apply(entry.id, it) }
            ComparisonField.DATE_ADDED -> compareDates(entry.dateAdded)
            ComparisonField.FETCH_INTERVAL -> value.toIntOrNull()
                ?.let { queryComparator.apply(abs(entry.fetchInterval), it) }
            ComparisonField.NEXT_UPDATE -> compareDates(entry.nextUpdate)
            ComparisonField.UNREAD -> item.unconsumedCount?.let { count ->
                value.toLongOrNull()?.let { queryComparator.apply(count, it) }
            }
            ComparisonField.READ -> item.consumedCount?.let { count ->
                value.toLongOrNull()?.let { queryComparator.apply(count, it) }
            }
            ComparisonField.TOTAL -> item.totalCount?.let { count ->
                value.toLongOrNull()?.let { queryComparator.apply(count, it) }
            }
            // Out of 10, as the entry's page shows it
            ComparisonField.RATING -> entry.rating?.let { rating ->
                value.toDoubleOrNull()?.let { queryComparator.apply(rating.score / 10.0, it) }
            }
        } ?: false

        return if (negated) !match else match
    }

    /** The language's name as an entry's page writes it, which the page can search the library for. */
    private fun languageName(language: String): String? =
        languageNames.getOrPut(language) { LocaleHelper.getSourceLanguageName(language)?.name }

    private companion object {
        val SOURCE_FIELDS = setOf(EntryField.SOURCE, EntryField.SOURCE_ID, EntryField.LANGUAGE)
        const val LOCAL_SOURCE_ID_ALIAS = "local"
        const val MULTI_SOURCE_ID_ALIAS = "multi"
    }
}
