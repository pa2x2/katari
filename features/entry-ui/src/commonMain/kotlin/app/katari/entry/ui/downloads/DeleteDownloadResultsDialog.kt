package app.katari.entry.ui.downloads

import androidx.compose.runtime.Composable
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Delete
import app.katari.presentation.kit.dialog.ConfirmDialog
import tachiyomi.domain.download.model.DownloadSharing
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

/**
 * Asks before what was made of [count] downloaded chapters of [titles] titles, such as their translations, is deleted
 * while the downloads stay.
 *
 * @param name names the chapter when it is only one.
 */
@Composable
fun DeleteDownloadResultsDialog(
    wording: DownloadResultWording,
    name: String?,
    count: Int,
    titles: Int,
    sharing: DownloadSharing,
    onDismissRequest: () -> Unit,
    onConfirm: () -> Unit,
) {
    ConfirmDialog(
        title = name?.let { stringResource(wording.deleteOf, it) }
            ?: pluralStringResource(wording.deleteSeveral, count, count),
        text = listOfNotNull(
            pluralStringResource(wording.consequence, count),
            sharedLossText(sharing, wording.sharedLoss, count, titles),
        ).joinToString("\n\n"),
        confirmLabel = stringResource(MR.strings.action_delete),
        onConfirm = {
            onDismissRequest()
            onConfirm()
        },
        onDismissRequest = onDismissRequest,
        destructive = true,
        icon = MaterialSymbols.Rounded.Delete,
    )
}
