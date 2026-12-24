package eu.kanade.presentation.more.settings.screen.browse.longpress

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Modifier
import app.katari.core.common.CustomPreferences
import app.katari.core.common.sanitizeBrowseLongPressActionPriority
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Add
import app.katari.presentation.kit.layout.RowList
import app.katari.presentation.kit.list.ReorderHandle
import app.katari.presentation.kit.list.ReorderPosition
import app.katari.presentation.kit.list.ReorderableRowGroupItem
import app.katari.presentation.kit.list.RowGroupGap
import app.katari.presentation.kit.list.RowGroupHeader
import app.katari.presentation.kit.list.RowGroupItem
import app.katari.presentation.kit.list.RowGroupNote
import app.katari.presentation.kit.list.RowGroupPosition
import app.katari.presentation.kit.list.SettingsRow
import app.katari.presentation.kit.list.dragsWithMouse
import eu.kanade.presentation.browse.components.SourcePickerSheet
import sh.calvin.reorderable.rememberReorderableLazyListState
import tachiyomi.domain.source.model.Source
import tachiyomi.domain.source.service.SourceManager
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/** The profile's default long-press priority, which can be reordered, and the sources that override it. */
@Composable
internal fun LongPressActionsOverview(
    defaultPriority: List<CustomPreferences.BrowseLongPressAction>,
    overrides: Map<Long, List<CustomPreferences.BrowseLongPressAction>>,
    sources: List<Source>,
    sourceManager: SourceManager,
    onDefaultPriorityChange: (List<CustomPreferences.BrowseLongPressAction>) -> Unit,
    onAddOverride: (Long) -> Unit,
    onOpenOverride: (Long) -> Unit,
    contentPadding: PaddingValues,
) {
    val priority = remember(defaultPriority) {
        sanitizeBrowseLongPressActionPriority(defaultPriority).toMutableStateList()
    }
    val listState = rememberLazyListState()
    fun move(from: Int, to: Int) {
        priority.add(to, priority.removeAt(from))
        onDefaultPriorityChange(priority.toList())
    }
    val reorderableState = rememberReorderableLazyListState(listState, contentPadding) { from, to ->
        val fromIndex = priority.indexOfFirst { actionKey(it) == from.key }
        val toIndex = priority.indexOfFirst { actionKey(it) == to.key }
        if (fromIndex == -1 || toIndex == -1) return@rememberReorderableLazyListState
        move(fromIndex, toIndex)
    }
    var showSourcePicker by rememberSaveable { mutableStateOf(false) }
    val sourceById = remember(sources) { sources.associateBy(Source::id) }
    val overriddenSourceIds = overrides.keys.sortedBy { sourceId ->
        sourceById[sourceId]?.visualName ?: sourceManager.getDisplayInfo(sourceId).name
    }

    RowList(
        modifier = Modifier.fillMaxSize(),
        state = listState,
        contentPadding = contentPadding,
    ) {
        item {
            RowGroupHeader(stringResource(MR.strings.pref_browse_long_press_action_default_profile))
        }
        item { LongPressActionsExplanation() }
        itemsIndexed(priority, key = { _, action -> actionKey(action) }) { index, action ->
            ReorderableRowGroupItem(
                state = reorderableState,
                key = actionKey(action),
                position = RowGroupPosition.of(index, priority.size),
                reorder = ReorderPosition(index, priority.size) { to -> move(index, to) },
            ) {
                LongPressActionRow(
                    action = action,
                    supportingText = defaultActionSupportingText(action),
                    modifier = Modifier.dragsWithMouse(this),
                    handle = { ReorderHandle(Modifier.draggableHandle()) },
                )
            }
        }
        item { RowGroupGap() }
        item {
            RowGroupHeader(stringResource(MR.strings.pref_browse_long_press_action_source_overrides))
        }
        if (overrides.isEmpty()) {
            item {
                RowGroupNote(stringResource(MR.strings.pref_browse_long_press_action_no_source_overrides))
            }
        }
        // The overriding sources and the row that adds one share a card.
        val overrideCount = overriddenSourceIds.size + 1
        itemsIndexed(overriddenSourceIds, key = { _, sourceId -> "source:$sourceId" }) { index, overriddenSourceId ->
            RowGroupItem(RowGroupPosition.of(index, overrideCount)) {
                SettingsRow(
                    title =
                    sourceById[overriddenSourceId]?.name ?: sourceManager.getDisplayInfo(overriddenSourceId).name,
                    subtitle = browseLongPressPrioritySummary(overrides.getValue(overriddenSourceId)),
                    opensPage = true,
                    onClick = { onOpenOverride(overriddenSourceId) },
                )
            }
        }
        item {
            RowGroupItem(RowGroupPosition.of(overrideCount - 1, overrideCount)) {
                SettingsRow(
                    title = stringResource(MR.strings.pref_browse_long_press_action_add_source_override),
                    icon = MaterialSymbols.Rounded.Add,
                    onClick = { showSourcePicker = true },
                )
            }
        }
    }

    if (showSourcePicker) {
        SourcePickerSheet(
            title = stringResource(MR.strings.select_source),
            sources = sources.filterNot { it.id in overrides },
            onSelect = {
                showSourcePicker = false
                onAddOverride(it.id)
            },
            onDismissRequest = { showSourcePicker = false },
        )
    }
}
