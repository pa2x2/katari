package eu.kanade.presentation.entry.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import app.katari.core.platform.currentPlatformContext
import app.katari.presentation.kit.dialog.ChoiceDialog
import app.katari.presentation.kit.dialog.DialogAction
import app.katari.presentation.kit.list.TriStateRow
import eu.kanade.presentation.entry.entryTypePresentation
import eu.kanade.tachiyomi.source.entry.EntryType
import eu.kanade.tachiyomi.util.system.LocaleHelper
import tachiyomi.core.common.preference.TriState
import tachiyomi.domain.entry.model.EntryLanguage
import tachiyomi.domain.entry.model.EntryLanguages
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

/**
 * Picks the languages of a series whose chapters are hidden; each row toggles between shown and excluded. Reset goes
 * back to hiding the languages the person uses no sources in.
 */
@Composable
fun LanguageFilterDialog(
    entryType: EntryType,
    languages: EntryLanguages,
    onDismissRequest: () -> Unit,
    onConfirm: (hidden: Set<String>) -> Unit,
) {
    val context = currentPlatformContext()
    val sorted = remember(languages) {
        languages.languages.sortedWith(compareBy(LocaleHelper.comparator, EntryLanguage::language))
    }
    var hidden by remember(languages) { mutableStateOf(languages.hidden) }
    ChoiceDialog(
        title = stringResource(MR.strings.exclude_languages),
        options = sorted,
        optionLabel = { LocaleHelper.getSourceDisplayName(it.language, context) },
        onDismissRequest = onDismissRequest,
        confirm = DialogAction(stringResource(MR.strings.action_save), onClick = {
            onConfirm(hidden)
            onDismissRequest()
        }),
        dismiss = DialogAction(stringResource(MR.strings.action_cancel), onDismissRequest),
        neutral = DialogAction(
            label = stringResource(MR.strings.action_reset),
            onClick = { hidden = languages.hiddenByDefault },
        ),
        optionKey = { it.language },
    ) { language ->
        val isHidden = language.language in hidden
        TriStateRow(
            title = LocaleHelper.getSourceDisplayName(language.language, context),
            subtitle = pluralStringResource(
                entryType.entryTypePresentation().childCountPlural,
                language.chapterCount,
                language.chapterCount,
            ),
            state = if (isHidden) TriState.ENABLED_NOT else TriState.DISABLED,
            onStateChange = { hidden = if (isHidden) hidden - language.language else hidden + language.language },
        )
    }
}
