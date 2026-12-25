package app.katari.presentation.kit.sheet

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.automirroredrounded.OpenInNew
import app.katari.presentation.kit.content.Icon
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.focus.FocusArea
import app.katari.presentation.kit.focus.rememberFocusScroller
import app.katari.presentation.kit.list.RowGroup
import app.katari.presentation.kit.list.SettingsRow
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole

/** A page outside the app that a details sheet points to, such as an engine's documentation. */
class DetailsLink(
    val label: String,
    val onClick: () -> Unit,
    val supportingLabel: String? = null,
)

/**
 * Explains one item, such as an engine or a library: optional [artwork], a title and [subtitle], an optional [status]
 * line, then its sections ([DetailsSection]) together in one card as wide as the sheet and its [links] as rows in a
 * second. As a side sheet its title row ends with a close button. Given as the details of a [ListWithDetails] that has
 * room for them beside its list, it is drawn in that pane instead, without a sheet.
 */
@Composable
fun DetailsSheet(
    title: String,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    artwork: (@Composable () -> Unit)? = null,
    status: (@Composable () -> Unit)? = null,
    links: List<DetailsLink> = emptyList(),
    content: @Composable ColumnScope.() -> Unit,
) {
    if (LocalDetailsInPane.current) {
        DetailsBody(
            title,
            subtitle,
            artwork,
            status,
            links,
            closeButton = false,
            modifier = modifier,
            content = content,
        )
        return
    }
    Sheet(onDismissRequest = onDismissRequest, modifier = modifier) {
        val scroll = rememberScrollState()
        FocusArea(scroller = rememberFocusScroller(scroll)) {
            DetailsBody(
                title = title,
                subtitle = subtitle,
                artwork = artwork,
                status = status,
                links = links,
                closeButton = true,
                modifier = Modifier.verticalScroll(scroll),
                content = content,
            )
        }
    }
}

@Composable
private fun DetailsBody(
    title: String,
    subtitle: String?,
    artwork: (@Composable () -> Unit)?,
    status: (@Composable () -> Unit)?,
    links: List<DetailsLink>,
    closeButton: Boolean,
    modifier: Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val spacing = KatariTheme.spacing
    // As much room under the details as over them; a panel keeps part of it itself
    val bottom = if (LocalSheetForm.current == SheetForm.Panel) spacing.xl - PanelBottomMargin else spacing.xl
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = bottom),
        verticalArrangement = Arrangement.spacedBy(spacing.l),
    ) {
        Column(
            modifier = Modifier.padding(start = spacing.rowInset, end = spacing.rowInset, top = spacing.xl),
            verticalArrangement = Arrangement.spacedBy(spacing.l),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(spacing.l),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                artwork?.invoke()
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                    Text(title, role = TextRole.SheetTitle)
                    if (subtitle != null) Text(subtitle, role = TextRole.Body, tone = ContentTone.Secondary)
                }
                if (closeButton) SheetCloseButton()
            }
            status?.invoke()
        }
        // The sections are one card, not a row to wrap beside another, so they take the whole of a wide sheet
        CompositionLocalProvider(LocalSheetColumns provides 1) {
            RowGroup(
                rows = listOf<@Composable () -> Unit> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(spacing.l),
                        verticalArrangement = Arrangement.spacedBy(spacing.l),
                        content = content,
                    )
                },
            )
        }
        if (links.isNotEmpty()) {
            RowGroup(
                rows = links.map<DetailsLink, @Composable () -> Unit> { link ->
                    {
                        SettingsRow(
                            title = link.label,
                            subtitle = link.supportingLabel,
                            trailing = {
                                Icon(
                                    MaterialSymbols.AutoMirroredRounded.OpenInNew,
                                    contentDescription = null,
                                    tone = ContentTone.Secondary,
                                )
                            },
                            onClick = link.onClick,
                        )
                    }
                },
            )
        }
    }
}

/** Whether a [DetailsSheet] is drawn in the details pane of a [ListWithDetails] rather than as a sheet. */
internal val LocalDetailsInPane = staticCompositionLocalOf { false }

/** A titled paragraph in a details sheet. */
@Composable
fun DetailsSection(title: String, body: String, modifier: Modifier = Modifier) {
    DetailsSection(title, modifier) {
        Text(body, role = TextRole.Body, tone = ContentTone.Secondary)
    }
}

@Composable
fun DetailsSection(title: String, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.xs)) {
        Text(title, role = TextRole.SectionTitle)
        content()
    }
}
