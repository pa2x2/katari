package eu.kanade.presentation.browse.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.automirroredrounded.ArrowForward
import app.katari.icons.materialsymbols.rounded.Refresh
import app.katari.icons.materialsymbols.roundedfilled.Error
import app.katari.presentation.kit.button.Button
import app.katari.presentation.kit.button.ButtonStyle
import app.katari.presentation.kit.content.Icon
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.feedback.ProblemAction
import app.katari.presentation.kit.list.RowGroupItem
import app.katari.presentation.kit.list.RowGroupPosition
import app.katari.presentation.kit.list.SettingsRow
import app.katari.presentation.kit.progress.LoadingIndicator
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import app.katari.ui.di.LocalAppUiGraph
import eu.kanade.presentation.util.rememberSourceErrorPresentation
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * One source's part of a search, as a card: a row that opens the source, then [content] with what it found. Unlike a
 * list's navigation rows, the row heads its own tappable results, so the arrow tells that it opens the source itself.
 */
@Composable
fun GlobalSearchResultItem(
    title: String,
    subtitle: String?,
    sourceId: Long,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    RowGroupItem(
        position = RowGroupPosition.Alone,
        modifier = modifier.padding(bottom = KatariTheme.spacing.m),
    ) {
        Column {
            SettingsRow(
                title = title,
                subtitle = subtitle,
                leading = { LocalAppUiGraph.current.sourceRows.Icon(sourceId = sourceId, modifier = Modifier) },
                trailing = { Icon(MaterialSymbols.AutoMirroredRounded.ArrowForward, contentDescription = null) },
                onClick = onClick,
            )
            content()
        }
    }
}

@Composable
fun GlobalSearchLoadingResultItem() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = KatariTheme.spacing.l),
    ) {
        LoadingIndicator(
            modifier = Modifier
                .size(KatariTheme.sizes.iconSmall)
                .align(Alignment.Center),
        )
    }
}

/** Why the source of a [GlobalSearchResultItem] couldn't be searched, with a way to ask it again or give it what it needs. */
@Composable
fun GlobalSearchErrorResultItem(sourceId: Long, error: Throwable, onRetry: () -> Unit) {
    val errors = rememberSourceErrorPresentation(sourceId, onFixed = onRetry)
    val action = errors.fixAction(error)
        ?: ProblemAction(stringResource(MR.strings.action_retry), onRetry, MaterialSymbols.Rounded.Refresh)
    Column(
        modifier = Modifier
            .padding(horizontal = KatariTheme.spacing.rowInset, vertical = KatariTheme.spacing.s)
            .fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.xs, Alignment.CenterVertically),
    ) {
        Icon(imageVector = MaterialSymbols.RoundedFilled.Error, contentDescription = null)
        Text(
            text = errors.message(error),
            role = TextRole.Body,
            textAlign = TextAlign.Center,
        )
        Button(
            label = action.label,
            onClick = action.onClick,
            style = ButtonStyle.Text,
            icon = action.icon,
        )
    }
}
