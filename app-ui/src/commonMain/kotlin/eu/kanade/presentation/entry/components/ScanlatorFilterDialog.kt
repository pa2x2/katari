package eu.kanade.presentation.entry.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Modifier
import app.katari.presentation.kit.dialog.ChoiceDialog
import app.katari.presentation.kit.dialog.DialogAction
import app.katari.presentation.kit.list.TriStateRow
import eu.kanade.presentation.entry.entryTypePresentation
import eu.kanade.tachiyomi.source.entry.EntryType
import tachiyomi.core.common.preference.TriState
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * Picks the scanlators whose chapters are hidden; each row toggles between shown and excluded. [entryType] names them,
 * such as a book's translators.
 */
@Composable
fun ScanlatorFilterDialog(
    entryType: EntryType,
    availableScanlators: Set<String>,
    excludedScanlators: Set<String>,
    onDismissRequest: () -> Unit,
    onConfirm: (Set<String>) -> Unit,
) {
    // An exclusion no chapter credits on its own, such as a joint credit saved before chapters listed their
    // scanlators, is listed too, so it can be cleared
    val sortedAvailableScanlators = remember(availableScanlators, excludedScanlators) {
        (availableScanlators + excludedScanlators).sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it })
    }
    val mutableExcludedScanlators = remember(excludedScanlators) { excludedScanlators.toMutableStateList() }
    val hasScanlators = sortedAvailableScanlators.isNotEmpty()
    val presentation = entryType.entryTypePresentation()
    ChoiceDialog(
        title = stringResource(presentation.excludeScanlatorsLabel),
        options = sortedAvailableScanlators,
        optionLabel = { it },
        onDismissRequest = onDismissRequest,
        text = if (hasScanlators) null else stringResource(presentation.noScanlatorsFoundLabel),
        confirm = if (hasScanlators) {
            DialogAction(stringResource(MR.strings.action_save), onClick = {
                onConfirm(mutableExcludedScanlators.toSet())
                onDismissRequest()
            })
        } else {
            null
        },
        dismiss = DialogAction(stringResource(MR.strings.action_cancel), onDismissRequest),
        neutral = when {
            !hasScanlators -> null
            mutableExcludedScanlators.isEmpty() -> DialogAction(
                stringResource(MR.strings.action_select_all),
                onClick = { mutableExcludedScanlators.addAll(availableScanlators) },
            )
            else -> DialogAction(
                stringResource(MR.strings.action_reset),
                onClick = mutableExcludedScanlators::clear,
            )
        },
        optionKey = { it },
    ) { scanlator ->
        val isExcluded = scanlator in mutableExcludedScanlators
        TriStateRow(
            title = scanlator,
            subtitle = stringResource(presentation.scanlatorNotCreditedLabel).takeIf {
                scanlator !in availableScanlators
            },
            state = if (isExcluded) TriState.ENABLED_NOT else TriState.DISABLED,
            onStateChange = {
                if (isExcluded) {
                    mutableExcludedScanlators.remove(scanlator)
                } else {
                    mutableExcludedScanlators.add(scanlator)
                }
            },
        )
    }
}
