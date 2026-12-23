package eu.kanade.tachiyomi.ui.browse.source.browse.filter.group

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.FilterListOff
import app.katari.icons.materialsymbols.rounded.MoreVert
import app.katari.icons.materialsymbols.rounded.RestartAlt
import app.katari.presentation.kit.button.IconButton
import app.katari.presentation.kit.content.TonedSpan
import app.katari.presentation.kit.list.CollapsibleRowGroupSubheader
import app.katari.presentation.kit.list.RowGroupSeparator
import app.katari.presentation.kit.menu.DropdownMenu
import app.katari.presentation.kit.menu.DropdownMenuItem
import app.katari.presentation.kit.theme.ContentTone
import eu.kanade.tachiyomi.source.entry.EntryFilter
import eu.kanade.tachiyomi.source.entry.filter.EntryFilterGroupSummary
import eu.kanade.tachiyomi.source.entry.filter.validationIssues
import eu.kanade.tachiyomi.ui.browse.source.browse.filter.activeCount
import eu.kanade.tachiyomi.ui.browse.source.browse.filter.canClear
import eu.kanade.tachiyomi.ui.browse.source.browse.filter.change.FilterChangeBadges
import eu.kanade.tachiyomi.ui.browse.source.browse.filter.change.FilterChanges
import eu.kanade.tachiyomi.ui.browse.source.browse.filter.clearSelection
import eu.kanade.tachiyomi.ui.browse.source.browse.filter.metadata
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * The tappable row that names a group, summarizes its selection, and opens or closes it.
 *
 * The subtitle is the source's own summary, else the host summary of the current selection, else the group's
 * description, else that anything goes; never missing, and one line in an open group, so picking doesn't move the
 * options. A reset action appears only while the group differs from its defaults, and clearing is offered
 * separately only when it would do something other than resetting.
 */
@Composable
internal fun GroupFilterHeader(
    filter: EntryFilter.Group<*>,
    state: FilterGroupUiState,
    changes: FilterChanges,
    changedOnly: Boolean,
    leadingDivider: Boolean,
    onReset: (EntryFilter<*>) -> Unit,
    onUpdate: () -> Unit,
) {
    val hasIssues = filter.validationIssues().isNotEmpty()
    LaunchedEffect(hasIssues) { if (hasIssues) state.expanded = true }
    LaunchedEffect(changedOnly) { if (changedOnly) state.expanded = true }
    val change = changes[filter]
    val sourceSummary = (filter as? EntryFilterGroupSummary)
        ?.selectionSummary(filter.state.filterIsInstance<EntryFilter<*>>())
        ?.takeIf { it.isNotBlank() }
    val hostSummary = filter.selectionSummary(changes).takeUnless { it.isEmpty }?.spans()
    val picked = sourceSummary?.let { listOf(TonedSpan(it)) } ?: hostSummary
    val subtitle = picked
        ?: listOf(
            TonedSpan(
                filter.metadata?.description?.takeIf {
                    it.isNotBlank()
                } ?: stringResource(MR.strings.filter_any),
            ),
        )
    val clearDiffersFromReset = filter.canClear() && !changes.hasEmptyDefault(filter) && filter.activeCount() != 0
    Column {
        if (leadingDivider) RowGroupSeparator()
        CollapsibleRowGroupSubheader(
            title = filter.name,
            summary = subtitle,
            summaryLines = if (state.expanded && picked != null) 1 else 2,
            expanded = state.expanded,
            onClick = { state.expanded = !state.expanded },
            error = hasIssues,
            actions = {
                FilterChangeBadges(change, hasIssues = hasIssues)
                if (change.isChanged) {
                    IconButton(
                        icon = MaterialSymbols.Rounded.RestartAlt,
                        contentDescription = stringResource(MR.strings.filter_reset_group, filter.name),
                        onClick = {
                            onReset(filter)
                            onUpdate()
                        },
                        tone = ContentTone.Primary,
                    )
                }
                if (clearDiffersFromReset) {
                    GroupClearMenu(filter.name) {
                        filter.clearSelection()
                        onUpdate()
                    }
                }
            },
        )
    }
}

@Composable
private fun GroupClearMenu(groupName: String, onClear: () -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(
            icon = MaterialSymbols.Rounded.MoreVert,
            contentDescription = stringResource(MR.strings.filter_group_actions, groupName),
            onClick = { expanded = true },
        )
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                label = stringResource(MR.strings.filter_clear),
                onClick = {
                    expanded = false
                    onClear()
                },
                icon = MaterialSymbols.Rounded.FilterListOff,
            )
        }
    }
}
