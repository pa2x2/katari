package eu.kanade.presentation.browse.components

import androidx.compose.runtime.Composable
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.pluralStringResource

/** What the row of a source that is off says it hides from the library; null when that is nothing. */
@Composable
internal fun hiddenTitlesText(count: Int): String? =
    if (count > 0) pluralStringResource(MR.plurals.titles_hidden, count, count) else null
