package eu.kanade.presentation.browse.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.katari.presentation.kit.button.Button
import app.katari.presentation.kit.button.ButtonStyle
import app.katari.presentation.kit.list.SettingsRow
import eu.kanade.tachiyomi.extension.model.SourceConflict
import eu.kanade.tachiyomi.util.system.LocaleHelper
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/** One line per source an extension doesn't provide, naming what does. */
@Composable
internal fun sourceConflictLines(conflicts: List<SourceConflict>): List<String> {
    return conflicts.map { stringResource(MR.strings.name_value, it.sourceLabel(), it.reason()) }
}

/** A source an extension has but another provides, with the action that makes this extension provide it instead. */
@Composable
internal fun ExtensionSourceConflictRow(
    conflict: SourceConflict,
    onClickUseForSource: (sourceKey: Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    SettingsRow(
        title = conflict.sourceLabel(),
        modifier = modifier,
        subtitle = conflict.reason(),
        trailing = conflict.sourceKey?.let { sourceKey ->
            {
                Button(
                    label = stringResource(MR.strings.ext_use_this_extension),
                    onClick = { onClickUseForSource(sourceKey) },
                    style = ButtonStyle.Tonal,
                )
            }
        },
    )
}

@Composable
private fun SourceConflict.reason(): String = providedBy
    ?.let { stringResource(MR.strings.ext_source_provided_by, it) }
    ?: stringResource(MR.strings.ext_source_id_taken)

@Composable
private fun SourceConflict.sourceLabel(): String = LocaleHelper.getSourceLanguageName(sourceLang)
    ?.let { stringResource(MR.strings.name_with_note, sourceName, it.name) }
    ?: sourceName
