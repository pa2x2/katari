package app.katari.sync.ui.question

import androidx.compose.runtime.Composable
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Delete
import app.katari.presentation.kit.list.RowAction
import app.katari.presentation.kit.list.RowActions
import app.katari.presentation.kit.list.SettingsRow
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * A profile deleted on one device while another changed things in it, kept until the person deletes or keeps it.
 * [onDelete] takes what to say once it is deleted.
 */
@Composable
internal fun ProfileDeletionQuestionCard(
    question: NamedQuestion.ProfileDeletion,
    onDelete: (message: String) -> Unit,
    onKeep: () -> Unit,
) {
    val profile = question.profileName ?: stringResource(MR.strings.sync_unknown_profile)
    val deleted = stringResource(MR.strings.sync_question_profile_deleted, profile)
    SettingsRow(
        title = stringResource(MR.strings.sync_question_profile_title, profile),
        subtitle = stringResource(
            MR.strings.sync_question_profile_text,
            question.deletedOn.inText(),
            question.changedOn.inText(),
        ),
        icon = MaterialSymbols.Rounded.Delete,
    )
    RowActions(
        listOf(
            RowAction(label = stringResource(MR.strings.action_delete), onClick = {
                onDelete(deleted)
            }, destructive = true),
            RowAction(label = stringResource(MR.strings.sync_action_keep_profile), onClick = onKeep),
        ),
    )
}
