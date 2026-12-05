package eu.kanade.presentation.browse.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.katari.presentation.kit.dialog.DialogAction
import app.katari.presentation.kit.layout.ScreenFrame
import app.katari.presentation.kit.sheet.Sheet
import app.katari.presentation.kit.sheet.SheetActions
import app.katari.presentation.kit.sheet.SheetBackdrop
import app.katari.presentation.kit.sheet.SheetHeader
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/** A filter sheet for a browse list: a title, the [content], and a Done button with an optional Reset beside it. */
@Composable
fun BrowseFilterSheet(
    title: String,
    onDismissRequest: () -> Unit,
    onReset: (() -> Unit)? = null,
    resetEnabled: Boolean = true,
    content: @Composable (Modifier) -> Unit,
) {
    Sheet(
        onDismissRequest = onDismissRequest,
        frame = ScreenFrame.Wide,
        capHeight = true,
        backdrop = SheetBackdrop.Light,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            SheetHeader(title = title)

            content(
                Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false),
            )

            SheetActions(
                confirm = DialogAction(stringResource(MR.strings.action_done), onDismissRequest),
                neutral = onReset?.let {
                    DialogAction(stringResource(MR.strings.action_reset), it, enabled = resetEnabled)
                },
            )
        }
    }
}
