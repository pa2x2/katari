package app.katari.entry.interactions.library

import app.katari.entry.interactions.presentation.EntryUpdateNotificationVocabulary
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.entry.model.numberLabel
import tachiyomi.i18n.text.joinToNames

/** @param numbered whether chapters may be told by their numbers rather than only counted. */
internal fun EntryUpdateNotificationVocabulary.describeLibraryUpdate(
    children: List<EntryChapter>,
    numbered: Boolean,
): EntryLibraryUpdateNotificationText {
    val displayableNumbers = children.asSequence()
        .filter { numbered && numberPolicy.admits(it) }
        .sortedBy(EntryChapter::chapterNumber)
        .mapNotNull(EntryChapter::numberLabel)
        .distinct()
        .toList()

    return when (displayableNumbers.size) {
        0 -> EntryLibraryUpdateNotificationText.PluralText(
            resource = childGeneric,
            quantity = children.size,
            arguments = listOf(children.size),
        )
        1 -> describeSingleNumber(displayableNumbers.first(), children.size - displayableNumbers.size)
        else -> describeMultipleNumbers(displayableNumbers)
    }
}

private fun EntryUpdateNotificationVocabulary.describeSingleNumber(
    number: String,
    remaining: Int,
): EntryLibraryUpdateNotificationText {
    return if (remaining == 0) {
        EntryLibraryUpdateNotificationText.StringText(childSingle, listOf(number))
    } else {
        EntryLibraryUpdateNotificationText.StringText(childSingleAndMore, listOf(number, remaining))
    }
}

private fun EntryUpdateNotificationVocabulary.describeMultipleNumbers(
    numbers: List<String>,
): EntryLibraryUpdateNotificationText {
    val displayed = numbers.take(maxDisplayedNumbers)
    val remaining = numbers.size - displayed.size
    return if (remaining > 0) {
        EntryLibraryUpdateNotificationText.PluralText(
            resource = childMultipleAndMore,
            quantity = remaining,
            arguments = listOf(displayed.joinToNames(), remaining),
        )
    } else {
        EntryLibraryUpdateNotificationText.StringText(
            resource = childMultiple,
            arguments = listOf(displayed.joinToNames()),
        )
    }
}
