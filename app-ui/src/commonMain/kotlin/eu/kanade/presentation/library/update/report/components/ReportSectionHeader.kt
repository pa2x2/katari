package eu.kanade.presentation.library.update.report.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import app.katari.presentation.kit.button.Button
import app.katari.presentation.kit.button.ButtonSize
import app.katari.presentation.kit.button.ButtonStyle
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.list.RowGroupHeader
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.TextRole
import dev.icerock.moko.resources.StringResource
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/** The header of one outcome of the report, with how many entries had it; [isError] marks failures. */
@Composable
internal fun ReportSectionHeader(
    icon: ImageVector,
    title: StringResource,
    count: Int,
    modifier: Modifier = Modifier,
    isError: Boolean = false,
    trailing: (@Composable () -> Unit)? = null,
) {
    RowGroupHeader(
        text = stringResource(title),
        modifier = modifier,
        icon = icon,
        tone = if (isError) ContentTone.Error else ContentTone.Inherit,
        actions = {
            Text(text = count.toString(), role = TextRole.Label, tone = ContentTone.Secondary)
            trailing?.invoke()
        },
    )
}

/** Checks every entry of a section that failed again, at the end of the section's header. */
@Composable
internal fun RetryAllButton(onClick: () -> Unit) {
    Button(
        label = stringResource(MR.strings.action_retry_all),
        onClick = onClick,
        style = ButtonStyle.Text,
        size = ButtonSize.Small,
    )
}
