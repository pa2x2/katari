package app.katari.subtitlesearch.ui.language

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import app.katari.language.api.name.languageNames
import app.katari.language.api.tag.LanguageTag
import app.katari.presentation.kit.dialog.ChoiceDialog
import app.katari.presentation.kit.dialog.DialogAction
import app.katari.presentation.kit.list.CheckRow
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * The languages subtitles are searched in, [languages] checked, picked among every one a service [offered]: from the
 * player's search page and from Settings. [onDone] takes the checked ones, at least one.
 */
@Composable
fun SubtitleLanguagesDialog(
    languages: List<LanguageTag>,
    offered: List<LanguageTag>,
    onDismissRequest: () -> Unit,
    onDone: (Set<LanguageTag>) -> Unit,
) {
    var picked by remember(languages) { mutableStateOf(languages.toSet()) }
    val names = remember(offered) { languageNames(offered) }
    ChoiceDialog(
        title = stringResource(MR.strings.subtitle_search_languages),
        options = names,
        optionLabel = { it.name },
        optionKey = { it.tag.value },
        onDismissRequest = onDismissRequest,
        confirm = DialogAction(
            label = stringResource(MR.strings.action_done),
            onClick = { onDone(picked) },
            enabled = picked.isNotEmpty(),
        ),
        dismiss = DialogAction(label = stringResource(MR.strings.action_cancel), onClick = onDismissRequest),
    ) { language ->
        CheckRow(
            title = language.name,
            subtitle = language.nativeName,
            checked = language.tag in picked,
            onCheckedChange = { checked -> picked = if (checked) picked + language.tag else picked - language.tag },
        )
    }
}
