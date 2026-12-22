package eu.kanade.presentation.entry.components

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import app.katari.core.platform.currentPlatformContext
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.automirroredrounded.KeyboardArrowRight
import app.katari.presentation.kit.content.Icon
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import eu.kanade.tachiyomi.util.system.LocaleHelper
import tachiyomi.domain.entry.model.EntryLanguages
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.util.clickableNoIndication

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
    Row(
        modifier = modifier.clickableNoIndication(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = listOfNotNull(shown, hidden).joinToString(" · "),
            modifier = Modifier.weight(1f, fill = false),
            role = TextRole.Supporting,
            tone = ContentTone.Secondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Icon(
            imageVector = MaterialSymbols.AutoMirroredRounded.KeyboardArrowRight,
            contentDescription = null,
            modifier = Modifier.size(KatariTheme.sizes.iconSmall),
            tone = ContentTone.Secondary,
        )
    }
}
