package eu.kanade.tachiyomi.ui.browse.migration.entry.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import app.katari.entry.ui.cover.EntryCover
import app.katari.presentation.kit.content.LibraryMetrics
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.content.entryCoverScale
import app.katari.presentation.kit.list.CoverRow
import app.katari.presentation.kit.list.CoverRowSlot
import app.katari.presentation.kit.list.treeBranch
import app.katari.presentation.kit.list.treeStem
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import eu.kanade.tachiyomi.source.entry.EntryItemOrientation
import eu.kanade.tachiyomi.ui.browse.migration.entry.models.MigrationEntrySelectionAvailability
import eu.kanade.tachiyomi.ui.browse.migration.entry.models.MigrationEntrySelectionGroup
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.service.mergedTitleCount
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

@Composable
fun MigrateEntrySelectionGroup(
    group: MigrationEntrySelectionGroup,
    itemOrientation: EntryItemOrientation,
    selection: Set<Long>,
    onToggleSelection: (Long) -> Unit,
    onToggleGroup: (Set<Long>) -> Unit,
    onLongClickItem: (Long) -> Unit,
    onInspect: (Long, Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (!group.isMerged) {
        val member = group.eligibleMembers.single()
        MigrateEntrySelectionItem(
            entry = member.entry,
            itemOrientation = itemOrientation,
            consumedCount = member.progress.consumedCount,
            totalCount = member.progress.totalCount,
            isSelected = member.entry.id in selection,
            onToggleSelection = { onToggleSelection(member.entry.id) },
            onLongClick = { onLongClickItem(member.entry.id) },
            onInspect = { onInspect(member.entry.id, false) },
            modifier = modifier,
        )
        return
    }

    val root = group.members.first { it.entry.id == group.rootEntryId }
    val children = group.members.filterNot { it.entry.id == group.rootEntryId }
    val selectedMemberCount = group.eligibleEntryIds.count(selection::contains)
    val groupSelectionState = when (selectedMemberCount) {
        0 -> ToggleableState.Off
        group.eligibleEntryIds.size -> ToggleableState.On
        else -> ToggleableState.Indeterminate
    }
    var expanded by rememberSaveable(group.key) { mutableStateOf(true) }
    val titleCount = group.visibleEntry.mergedTitleCount(group.totalMemberCount)
    val rootSummary = pluralStringResource(
        MR.plurals.migrationEntriesScreen_mergedGroupSummary,
        titleCount,
        titleCount,
    )
    val rootRole = when (root.availability) {
        MigrationEntrySelectionAvailability.ELIGIBLE,
        MigrationEntrySelectionAvailability.MOVES_ALONG,
        -> rootSummary
        MigrationEntrySelectionAvailability.OTHER_SOURCE -> stringResource(
            MR.strings.migrationEntriesScreen_retainedMergedMember,
            root.sourceName,
            rootSummary,
        )
        MigrationEntrySelectionAvailability.UNAVAILABLE -> stringResource(
            MR.strings.migrationEntriesScreen_unavailableMergedMember,
            root.sourceName,
            rootSummary,
        )
    }
    val coverSlot = LibraryMetrics.rowWideCoverSlot * entryCoverScale()
    val rootCoverHalfHeight = when (itemOrientation) {
        EntryItemOrientation.VERTICAL -> coverSlot.height / 2
        EntryItemOrientation.HORIZONTAL -> coverSlot.width / EntryCover.Wide.ratio / 2
    }
    // The vertical line linking a merged group's members runs under the middle of the root's cover slot, which starts
    // after CoverRow's own start inset.
    val treeConnectorX = KatariTheme.spacing.m + coverSlot.width / 2

    Column(modifier = modifier) {
        MigrateEntrySelectionItem(
            entry = root.entry,
            itemOrientation = itemOrientation,
            consumedCount = root.progress.consumedCount,
            totalCount = root.progress.totalCount,
            mergeRole = rootRole,
            isSelected = groupSelectionState != ToggleableState.Off,
            selectionState = groupSelectionState,
            onToggleSelection = { onToggleGroup(group.eligibleEntryIds) },
            onLongClick = null,
            onInspect = { onInspect(root.entry.id, false) },
            expanded = expanded,
            onToggleExpanded = { expanded = !expanded },
            modifier = if (expanded) {
                Modifier.treeStem(x = treeConnectorX, stemTop = rootCoverHalfHeight)
            } else {
                Modifier
            },
        )

        val motion = KatariTheme.motion
        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(motion.move()) + fadeIn(motion.fade()),
            exit = shrinkVertically(motion.move()) + fadeOut(motion.fade()),
        ) {
            Column {
                children.forEachIndexed { index, member ->
                    MigrationEntryTreeChild(
                        connectorX = treeConnectorX,
                        isLast = index == children.lastIndex,
                    ) { childModifier ->
                        when (member.availability) {
                            MigrationEntrySelectionAvailability.ELIGIBLE -> {
                                MigrateEntrySelectionItem(
                                    entry = member.entry,
                                    itemOrientation = itemOrientation,
                                    consumedCount = member.progress.consumedCount,
                                    totalCount = member.progress.totalCount,
                                    mergeRole = stringResource(MR.strings.label_member),
                                    isSelected = member.entry.id in selection,
                                    onToggleSelection = { onToggleSelection(member.entry.id) },
                                    onLongClick = { onLongClickItem(member.entry.id) },
                                    onInspect = { onInspect(member.entry.id, true) },
                                    modifier = childModifier,
                                )
                            }
                            MigrationEntrySelectionAvailability.MOVES_ALONG -> MigrationEntryMergeContextItem(
                                entry = member.entry,
                                itemOrientation = itemOrientation,
                                supportingText = stringResource(
                                    MR.strings.migrationEntriesScreen_movesWith,
                                    root.entry.displayTitle,
                                ),
                                onInspect = { onInspect(member.entry.id, true) },
                                modifier = childModifier,
                            )
                            MigrationEntrySelectionAvailability.OTHER_SOURCE -> MigrationEntryMergeContextItem(
                                entry = member.entry,
                                itemOrientation = itemOrientation,
                                supportingText = stringResource(
                                    MR.strings.migrationEntriesScreen_retainedMergedMember,
                                    member.sourceName,
                                    stringResource(MR.strings.label_member),
                                ),
                                onInspect = { onInspect(member.entry.id, true) },
                                modifier = childModifier,
                            )
                            MigrationEntrySelectionAvailability.UNAVAILABLE -> MigrationEntryMergeContextItem(
                                entry = member.entry,
                                itemOrientation = itemOrientation,
                                supportingText = stringResource(
                                    MR.strings.migrationEntriesScreen_unavailableMergedMember,
                                    member.sourceName,
                                    stringResource(MR.strings.label_member),
                                ),
                                onInspect = { onInspect(member.entry.id, true) },
                                modifier = childModifier,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MigrationEntryTreeChild(
    connectorX: Dp,
    isLast: Boolean,
    content: @Composable (Modifier) -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .treeBranch(x = connectorX, last = isLast),
    ) {
        content(Modifier.padding(start = connectorX))
    }
}

@Composable
private fun MigrationEntryMergeContextItem(
    entry: Entry,
    itemOrientation: EntryItemOrientation,
    supportingText: String,
    onInspect: () -> Unit,
    modifier: Modifier = Modifier,
) {
    CoverRow(
        cover = { MigrateEntrySelectionCover(entry = entry, itemOrientation = itemOrientation, onInspect = onInspect) },
        modifier = modifier,
        onClick = onInspect,
        coverSlot = CoverRowSlot.Wide,
    ) {
        Text(
            text = entry.displayTitle,
            role = TextRole.ItemTitle,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = supportingText,
            role = TextRole.Supporting,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
