package tachiyomi.domain.entry.adapter

import eu.kanade.domain.source.language.statedLanguage
import eu.kanade.tachiyomi.source.entry.ChapterCounts
import eu.kanade.tachiyomi.source.entry.EntryCounts
import eu.kanade.tachiyomi.source.entry.EntryFact
import eu.kanade.tachiyomi.source.entry.EntryLink
import eu.kanade.tachiyomi.source.entry.EntryRating

/*
 * What a source or another app's backup says about a title, made what the app keeps: nothing blank, no count below
 * zero, no score off the scale and no link that isn't a web address.
 */

fun EntryRating.asStored(): EntryRating = EntryRating(score.coerceIn(0, MAX_SCORE), votes?.takeIf { it >= 0 })

fun EntryCounts.asStored(): EntryCounts = EntryCounts(views.counted(), likes.counted(), followers.counted())

fun ChapterCounts.asStored(): ChapterCounts = ChapterCounts(views.counted(), likes.counted())

fun List<EntryFact>.storedFacts(): List<EntryFact> = mapNotNull { fact ->
    EntryFact(fact.label.trim(), fact.value.trim()).takeIf { it.label.isNotEmpty() && it.value.isNotEmpty() }
}

fun List<EntryLink>.storedLinks(): List<EntryLink> = mapNotNull { link ->
    EntryLink(link.label.trim(), link.url.trim(), statedLanguage(link.language))
        .takeIf { it.label.isNotEmpty() && WEB_ADDRESS.containsMatchIn(it.url) }
}

private fun Long?.counted(): Long? = takeIf { it != null && it >= 0 }

private const val MAX_SCORE = 100
private val WEB_ADDRESS = Regex("^https?://\\S", RegexOption.IGNORE_CASE)
