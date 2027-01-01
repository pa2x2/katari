package eu.kanade.presentation.library

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import app.katari.core.platform.PlatformContext
import app.katari.core.platform.currentPlatformContext
import app.katari.entry.interactions.child.resolve
import app.katari.entry.interactions.lifecycle.profile.EntryCopyReading
import app.katari.entry.interactions.lifecycle.profile.EntryProfileMoveConflict
import app.katari.entry.interactions.lifecycle.profile.EntryProfileMoveConflictResolution
import app.katari.entry.interactions.lifecycle.profile.EntryProfileMoveResult
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Lock
import app.katari.presentation.kit.content.Icon
import app.katari.presentation.kit.dialog.ChoiceDialog
import app.katari.presentation.kit.dialog.DialogAction
import app.katari.presentation.kit.list.ChoiceRow
import app.katari.presentation.kit.list.SettingsRow
import app.katari.profiles.core.Profile
import eu.kanade.presentation.entry.entryTypePresentation
import eu.kanade.tachiyomi.source.entry.EntryType
import tachiyomi.domain.category.model.Category
import tachiyomi.i18n.*
import tachiyomi.i18n.platform.pluralStringResource
import tachiyomi.i18n.platform.stringResource
import tachiyomi.i18n.text.joinToLine
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

@Composable
fun MoveEntriesProfileDialog(
    profiles: List<Profile>,
    onDismissRequest: () -> Unit,
    onProfileSelected: (Profile) -> Unit,
) {
    ChoiceDialog(
        title = stringResource(MR.strings.move_entries_select_profile),
        options = profiles,
        optionLabel = { it.name },
        onDismissRequest = onDismissRequest,
        dismiss = DialogAction(stringResource(MR.strings.action_cancel), onDismissRequest),
    ) { profile ->
        SettingsRow(
            title = profile.name,
            trailing = if (profile.requiresAuth) {
                {
                    Icon(
                        MaterialSymbols.Rounded.Lock,
                        contentDescription = stringResource(MR.strings.profiles_locked),
                    )
                }
            } else {
                null
            },
            onClick = { onProfileSelected(profile) },
        )
    }
}

@Composable
fun MoveEntriesCategoryDialog(
    categories: List<Category>,
    onDismissRequest: () -> Unit,
    onCategorySelected: (Long?) -> Unit,
) {
    var selectedCategoryId by remember { mutableLongStateOf(Category.UNCATEGORIZED_ID) }
    val defaultCategory = stringResource(MR.strings.default_category_name)
    // Null stands for the default category, where titles without one are
    val options: List<Category?> = listOf(null) + categories
    ChoiceDialog(
        title = stringResource(MR.strings.move_entries_select_category),
        options = options,
        optionLabel = { it?.name ?: defaultCategory },
        onDismissRequest = onDismissRequest,
        confirm = DialogAction(
            label = stringResource(MR.strings.action_move),
            onClick = { onCategorySelected(selectedCategoryId.takeUnless { it == Category.UNCATEGORIZED_ID }) },
        ),
        dismiss = DialogAction(stringResource(MR.strings.action_cancel), onDismissRequest),
    ) { category ->
        val id = category?.id ?: Category.UNCATEGORIZED_ID
        ChoiceRow(
            title = category?.name ?: defaultCategory,
            selected = selectedCategoryId == id,
            onClick = { selectedCategoryId = id },
        )
    }
}

/**
 * Asks which of two profiles' copies of a title stays, as only one can. Each choice shows how far its copy is and whose
 * progress goes; the copy that is further along starts picked.
 */
@Composable
fun MoveEntriesConflictDialog(
    conflict: EntryProfileMoveConflict,
    conflictNumber: Int,
    conflictCount: Int,
    sourceProfileName: String,
    destinationProfileName: String,
    sourceName: String,
    onDismissRequest: () -> Unit,
    onResolve: (EntryProfileMoveConflictResolution) -> Unit,
) {
    var picked by rememberSaveable(conflict.sourceEntry.id) {
        mutableStateOf(
            if (conflict.sourceIsFurther) {
                EntryProfileMoveConflictResolution.OVERWRITE_DESTINATION
            } else {
                EntryProfileMoveConflictResolution.KEEP_DESTINATION_REMOVE_SOURCE
            },
        )
    }
    val type = conflict.sourceEntry.type
    val options = listOf(
        MoveConflictOption(
            resolution = EntryProfileMoveConflictResolution.KEEP_DESTINATION_REMOVE_SOURCE,
            title = stringResource(MR.strings.move_entries_keep_copy, destinationProfileName),
            summary = copySummary(conflict.destinationReading, type, losing = sourceProfileName),
        ),
        MoveConflictOption(
            resolution = EntryProfileMoveConflictResolution.OVERWRITE_DESTINATION,
            title = stringResource(MR.strings.move_entries_replace_copy, sourceProfileName),
            summary = copySummary(conflict.sourceReading, type, losing = destinationProfileName),
        ),
        MoveConflictOption(
            resolution = EntryProfileMoveConflictResolution.KEEP_SOURCE,
            title = stringResource(MR.strings.move_entries_stay),
            summary = stringResource(MR.strings.move_entries_stay_summary),
        ),
    )
    val subject = listOfNotNull(
        stringResource(MR.strings.position_of_count, conflictNumber, conflictCount).takeIf { conflictCount > 1 },
        conflict.sourceEntry.displayTitle,
        sourceName,
    ).joinToLine()
    val mergeWarning = stringResource(MR.strings.move_entries_merge_warning, destinationProfileName)
        .takeIf { conflict.destinationMergeAffected }
    ChoiceDialog(
        title = stringResource(MR.strings.move_entries_conflict_title, destinationProfileName),
        text = listOfNotNull(subject, mergeWarning).joinToString("\n\n"),
        options = options,
        optionLabel = MoveConflictOption::title,
        onDismissRequest = onDismissRequest,
        confirm = DialogAction(stringResource(MR.strings.action_continue), onClick = { onResolve(picked) }),
        dismiss = DialogAction(stringResource(MR.strings.action_cancel), onDismissRequest),
    ) { option ->
        ChoiceRow(
            title = option.title,
            subtitle = option.summary,
            selected = picked == option.resolution,
            onClick = { picked = option.resolution },
        )
    }
}

private data class MoveConflictOption(
    val resolution: EntryProfileMoveConflictResolution,
    val title: String,
    val summary: String,
)

/** How far the copy that stays is, such as "5 chapters read · Page: 12", then whose progress goes. */
@Composable
private fun copySummary(reading: EntryCopyReading, type: EntryType, losing: String): String {
    val context = currentPlatformContext()
    val presentation = type.entryTypePresentation()
    val state = listOfNotNull(
        stringResource(MR.strings.statistics_finished).takeIf { reading.isFinished },
        pluralStringResource(presentation.completedChildCountPlural, reading.consumedCount, reading.consumedCount)
            .takeIf { reading.consumedCount > 0 && reading.totalCount > 1 },
        reading.furthestStarted?.resolve(context),
    ).ifEmpty { listOf(stringResource(MR.strings.label_not_started)) }
    return "${state.joinToLine()}\n${stringResource(MR.strings.move_entries_progress_lost, losing)}"
}

/** Says where the titles of a move went, or nothing when the person chose to leave them all where they were. */
fun PlatformContext.movedToProfileMessage(result: EntryProfileMoveResult, profile: Profile): String? {
    val moved = result.movedSelectedItemCount
    val stayed = result.skippedSelectedItemCount
    if (moved == 0) return null
    val movedText = pluralStringResource(MR.plurals.move_entries_moved, moved, moved, profile.name)
    if (stayed == 0) return movedText
    return stringResource(
        MR.strings.list_pair,
        movedText,
        pluralStringResource(MR.plurals.move_entries_stayed, stayed, stayed),
    )
}
