package eu.kanade.presentation.more.stats.recap.story

import androidx.compose.runtime.Composable
import app.katari.presentation.kit.dialog.ChoiceDialog
import app.katari.presentation.kit.dialog.DialogAction
import app.katari.presentation.kit.list.CheckRow
import eu.kanade.tachiyomi.ui.stats.recap.RecapListedTitle
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/** The titles of a recap, ticked while it shows them. */
@Composable
internal fun RecapTitlesDialog(
    titles: List<RecapListedTitle>,
    onShownChange: (entryId: Long, shown: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    ChoiceDialog(
        title = stringResource(MR.strings.statistics_recap_titles),
        text = stringResource(MR.strings.statistics_recap_titles_text),
        options = titles,
        optionLabel = RecapListedTitle::title,
        optionKey = RecapListedTitle::entryId,
        onDismissRequest = onDismiss,
        confirm = DialogAction(stringResource(MR.strings.action_done), onDismiss),
    ) { title ->
        CheckRow(
            title = title.title,
            checked = title.shown,
            onCheckedChange = { onShownChange(title.entryId, it) },
        )
    }
}
