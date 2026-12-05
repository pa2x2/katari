package eu.kanade.presentation.more.settings.widget

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.toMutableStateList
import app.katari.presentation.kit.dialog.ChoiceDialog
import app.katari.presentation.kit.dialog.DialogAction
import app.katari.presentation.kit.list.TriStateRow
import tachiyomi.core.common.preference.TriState
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

@Composable
fun <T> TriStateListDialog(
    title: String,
    message: String? = null,
    items: List<T>,
    initialChecked: List<T>,
    initialInversed: List<T>,
    itemLabel: @Composable (T) -> String,
    onDismissRequest: () -> Unit,
    onValueChanged: (newIncluded: List<T>, newExcluded: List<T>) -> Unit,
) {
    val selected = remember {
        items
            .map {
                when (it) {
                    in initialChecked -> TriState.ENABLED_IS
                    in initialInversed -> TriState.ENABLED_NOT
                    else -> TriState.DISABLED
                }
            }
            .toMutableStateList()
    }
    val labels = items.map { itemLabel(it) }
    ChoiceDialog(
        title = title,
        options = items.indices.toList(),
        optionLabel = { labels[it] },
        onDismissRequest = onDismissRequest,
        text = message,
        confirm = DialogAction(
            label = stringResource(MR.strings.action_save),
            onClick = {
                val included = items.filterIndexed { index, _ -> selected[index] == TriState.ENABLED_IS }
                val excluded = items.filterIndexed { index, _ -> selected[index] == TriState.ENABLED_NOT }
                onValueChanged(included, excluded)
            },
        ),
        dismiss = DialogAction(stringResource(MR.strings.action_cancel), onClick = onDismissRequest),
    ) { index ->
        TriStateRow(
            title = labels[index],
            state = selected[index],
            onStateChange = { selected[index] = it },
        )
    }
}
