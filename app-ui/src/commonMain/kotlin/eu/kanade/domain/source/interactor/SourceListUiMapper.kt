package eu.kanade.domain.source.interactor

import kotlinx.collections.immutable.toImmutableList
import tachiyomi.domain.source.model.Pin
import tachiyomi.domain.source.model.Source
import java.util.TreeMap

object SourceListUiMapper {

    /**
     * While [query] is non-blank, only sources whose name contains it are listed, and the last-used entry is left out
     * so each matching source is listed once. The [turnedOff] ones it finds are listed apart.
     */
    fun map(
        sources: List<Source>,
        query: String = "",
        turnedOff: List<TurnedOffSource> = emptyList(),
    ): SourceListState {
        val trimmed = query.trim()
        val listed = if (trimmed.isEmpty()) {
            sources
        } else {
            sources.filter { !it.isUsedLast && it.nameMatches(trimmed) }
        }

        val map = TreeMap<String, MutableList<Source>> { d1, d2 ->
            when {
                d1 == SourceListState.LAST_USED_KEY && d2 != SourceListState.LAST_USED_KEY -> -1
                d2 == SourceListState.LAST_USED_KEY && d1 != SourceListState.LAST_USED_KEY -> 1
                d1 == SourceListState.PINNED_KEY && d2 != SourceListState.PINNED_KEY -> -1
                d2 == SourceListState.PINNED_KEY && d1 != SourceListState.PINNED_KEY -> 1
                d1 == "" && d2 != "" -> 1
                d2 == "" && d1 != "" -> -1
                else -> d1.compareTo(d2)
            }
        }

        val byLang = listed.groupByTo(map) {
            when {
                it.isUsedLast -> SourceListState.LAST_USED_KEY
                Pin.Actual in it.pin -> SourceListState.PINNED_KEY
                else -> it.lang
            }
        }

        return SourceListState(
            isLoading = false,
            hasSources = sources.isNotEmpty() || turnedOff.isNotEmpty(),
            groups = byLang
                .map { SourceGroup(language = it.key, sources = it.value.toImmutableList()) }
                .toImmutableList(),
            turnedOffMatches = turnedOff
                .filter { trimmed.isNotEmpty() && it.source.nameMatches(trimmed) }
                .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.source.name })
                .toImmutableList(),
            turnedOffCount = turnedOff.count { !it.languageOff },
        )
    }
}
