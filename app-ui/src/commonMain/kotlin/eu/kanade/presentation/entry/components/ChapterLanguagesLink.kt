package eu.kanade.presentation.entry.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.katari.core.platform.currentPlatformContext
import eu.kanade.tachiyomi.util.system.LocaleHelper
import tachiyomi.domain.entry.model.EntryLanguages
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.pluralStringResource

/**
 * The languages of a series whose chapters are listed and how many are hidden, such as "English · 2 languages hidden",
 * opening the choice of them. Show it only while some are hidden.
 */
@Composable
internal fun ChapterLanguagesLink(
    languages: EntryLanguages,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = currentPlatformContext()
    val shown = languages.shown.sortedWith(LocaleHelper.comparator)
        .joinToString(", ") { LocaleHelper.getSourceDisplayName(it, context) }
        .takeIf(String::isNotEmpty)
    val hiddenCount = languages.hidden.size
    val hidden = pluralStringResource(MR.plurals.chapter_languages_hidden, hiddenCount, hiddenCount)
    ChapterHeaderLink(
        text = listOfNotNull(shown, hidden).joinToString(" · "),
        onClick = onClick,
        modifier = modifier,
    )
}
