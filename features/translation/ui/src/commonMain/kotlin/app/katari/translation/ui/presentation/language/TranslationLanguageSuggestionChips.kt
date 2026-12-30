package app.katari.translation.ui.presentation.language

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.katari.language.api.tag.LanguageTag
import app.katari.presentation.kit.chip.SuggestionChip
import app.katari.presentation.kit.theme.KatariTheme
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * One-tap languages that let a waiting translation continue, followed by one for the full picker.
 */
@Composable
internal fun TranslationLanguageSuggestionChips(
    languages: List<LanguageTag>,
    label: (LanguageTag) -> String,
    onSelect: (LanguageTag) -> Unit,
    onMore: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(KatariTheme.spacing.s),
    ) {
        languages.forEach { language ->
            SuggestionChip(label = label(language), onClick = { onSelect(language) })
        }
        SuggestionChip(label = stringResource(MR.strings.translation_language_more), onClick = onMore)
    }
}
