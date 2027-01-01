package eu.kanade.presentation.entry.components

import androidx.compose.runtime.Composable
import eu.kanade.presentation.entry.entryTypePresentation
import eu.kanade.tachiyomi.source.entry.EntryType
import tachiyomi.i18n.*
import tachiyomi.i18n.text.joinToLine
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

/**
 * What a part of an entry holds, such as one title of a merged entry or one volume: its source when given, its
 * chapters and, when any are left, its unread ones. Chapter-list headers and the Titles sheet say it the same way.
 */
@Composable
internal fun chapterCountSummary(sourceName: String?, childCount: Int, unreadCount: Int, entryType: EntryType): String {
    val presentation = entryType.entryTypePresentation()
    return listOfNotNull(
        sourceName,
        pluralStringResource(presentation.childCountPlural, childCount, childCount),
        unreadCount.takeIf { it > 0 }?.let {
            stringResource(
                MR.strings.name_value,
                stringResource(presentation.filterUnconsumedLabel),
                it,
            )
        },
    ).joinToLine()
}
