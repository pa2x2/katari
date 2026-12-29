package app.katari.sync.ui.choice

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.dialog.Dialog
import app.katari.presentation.kit.dialog.DialogAction
import app.katari.presentation.kit.list.ChoiceRow
import app.katari.sync.client.firstsync.SettingsWinner
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/** Asks whose values the settings [again] keep as they sync again, after this device changed them while they didn't. */
@Composable
internal fun SettingsAgainDialog(
    again: SettingsAgain,
    onAnswer: (SettingsWinner) -> Unit,
    onDismissRequest: () -> Unit,
) {
    var keep by rememberSaveable { mutableStateOf(SettingsWinner.ACCOUNT) }
    Dialog(
        onDismissRequest = onDismissRequest,
        title = again.questionTitle(),
        confirm = DialogAction(stringResource(MR.strings.sync_action_sync), { onAnswer(keep) }),
        dismiss = DialogAction(stringResource(MR.strings.action_cancel), onDismissRequest),
    ) {
        Column {
            Text(again.questionText())
            SettingsWinner.entries.forEach { winner ->
                ChoiceRow(title = again.answer(winner), selected = keep == winner, onClick = { keep = winner })
            }
        }
    }
}

/** Asks whose values settings turned back on keep, while the model waits for the answer. */
@Composable
internal fun SettingsAgainQuestion(model: WhatSyncsViewModel) {
    val again by model.asking.collectAsState()
    again?.let {
        SettingsAgainDialog(again = it, onAnswer = model::answer, onDismissRequest = model::dismissQuestion)
    }
}
