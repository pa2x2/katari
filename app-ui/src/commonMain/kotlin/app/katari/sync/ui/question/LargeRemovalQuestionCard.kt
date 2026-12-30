package app.katari.sync.ui.question

import androidx.compose.runtime.Composable
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Delete
import app.katari.presentation.kit.list.RowAction
import app.katari.presentation.kit.list.RowActions
import app.katari.presentation.kit.list.SettingsRow
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

/**
 * Many titles another device took out of the library, or a profile it deleted with titles in it, still here until the
 * person lets them go or keeps them. [onRemove] takes what to say once they are gone.
 */
@Composable
internal fun LargeRemovalQuestionCard(
    question: NamedQuestion.LargeRemoval,
    onRemove: (message: String) -> Unit,
    onKeep: () -> Unit,
) {
    val titles = question.question.titles
    val removedOn = question.removedOn.inText()
    val profile = question.question.profileUuid?.let {
        question.profileName ?: stringResource(MR.strings.sync_unknown_profile)
    }
    if (profile != null) {
        val deleted = stringResource(MR.strings.sync_question_profile_deleted, profile)
        SettingsRow(
            title = stringResource(MR.strings.sync_question_profile_title, profile),
            subtitle = pluralStringResource(
                MR.plurals.sync_question_profile_removal_text,
                titles,
                titles,
                removedOn,
            ),
            icon = MaterialSymbols.Rounded.Delete,
        )
        RowActions(
            listOf(
                RowAction(
                    label = stringResource(MR.strings.action_delete),
                    onClick = { onRemove(deleted) },
                    destructive = true,
                ),
                RowAction(label = stringResource(MR.strings.sync_action_keep_profile), onClick = onKeep),
            ),
        )
    } else {
        val removed = pluralStringResource(MR.plurals.sync_question_removal_done, titles, titles)
        SettingsRow(
            title = pluralStringResource(MR.plurals.sync_question_removal_title, titles, titles),
            subtitle = stringResource(MR.strings.sync_question_removal_text, removedOn),
            icon = MaterialSymbols.Rounded.Delete,
        )
        RowActions(
            listOf(
                RowAction(
                    label = stringResource(MR.strings.sync_action_remove_here_too),
                    onClick = { onRemove(removed) },
                    destructive = true,
                ),
                RowAction(label = stringResource(MR.strings.sync_action_keep_titles), onClick = onKeep),
            ),
        )
    }
}
