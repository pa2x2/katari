package eu.kanade.presentation.library.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.automirroredrounded.Label
import app.katari.icons.materialsymbols.rounded.Delete
import app.katari.icons.materialsymbols.rounded.DoneAll
import app.katari.icons.materialsymbols.rounded.Download
import app.katari.icons.materialsymbols.rounded.Info
import app.katari.icons.materialsymbols.rounded.Keep
import app.katari.icons.materialsymbols.rounded.Person
import app.katari.icons.materialsymbols.rounded.Refresh
import app.katari.icons.materialsymbols.rounded.RemoveDone
import app.katari.icons.materialsymbols.rounded.SwapHoriz
import app.katari.icons.materialsymbols.rounded.Update
import app.katari.icons.materialsymbols.roundedfilled.Favorite
import app.katari.icons.materialsymbols.roundedfilled.Keep
import app.katari.presentation.kit.navigation.SelectionActionBar
import app.katari.presentation.kit.navigation.SelectionActionLabels
import app.katari.presentation.kit.selection.ItemAction
import app.katari.presentation.kit.selection.SelectionActions
import app.katari.presentation.kit.theme.KatariTheme
import dev.icerock.moko.resources.StringResource
import eu.kanade.presentation.entry.DownloadAction
import eu.kanade.presentation.entry.EntryTypePresentation
import eu.kanade.presentation.entry.components.EntryActionIcons
import eu.kanade.presentation.entry.components.downloadChoices
import eu.kanade.presentation.entry.entryTypePresentation
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

@Composable
fun LibraryBottomActionMenu(
    visible: Boolean,
    actions: SelectionActions,
    modifier: Modifier = Modifier,
) {
    val motion = KatariTheme.motion
    AnimatedVisibility(
        visible = visible,
        enter = expandVertically(motion.move(), expandFrom = Alignment.Bottom),
        exit = shrinkVertically(motion.move(), shrinkTowards = Alignment.Bottom),
    ) {
        SelectionActionBar(actions = actions, modifier = modifier, labels = SelectionActionLabels.Shown)
    }
}

/** The actions on the library's selection, for its bar and for its covers' right-click menus. */
@Composable
fun librarySelectionActions(
    /** Null unless one title is selected and a tap on it opens its content rather than its details. */
    onDetailsClicked: (() -> Unit)?,
    onMergeClicked: (() -> Unit)?,
    /** Merging starts from one title, which Merge with… pairs with another, rather than joining the selection. */
    mergesOneTitle: Boolean,
    onPinClicked: (() -> Unit)?,
    pinSelection: Boolean,
    onChangeCategoryClicked: (() -> Unit)?,
    onMarkAsReadClicked: (() -> Unit)?,
    onMarkAsUnreadClicked: (() -> Unit)?,
    onDownloadClicked: ((DownloadAction) -> Unit)?,
    onDeleteDownloadsClicked: (() -> Unit)?,
    onRemoveClicked: (() -> Unit)?,
    onMigrateClicked: (() -> Unit)?,
    onMoveToProfileClicked: (() -> Unit)?,
    onCheckForUpdatesClicked: (() -> Unit)?,
    onUpdatesClicked: () -> Unit,
    markAsReadLabel: StringResource = MR.strings.action_mark_as_read,
    markAsUnreadLabel: StringResource = MR.strings.action_mark_as_unread,
    downloadPresentation: EntryTypePresentation = null.entryTypePresentation(),
    bookmarkedDownloadsSupported: Boolean,
): SelectionActions {
    val merge = onMergeClicked?.let {
        ItemAction(
            label = stringResource(if (mergesOneTitle) MR.strings.action_merge_with else MR.strings.action_merge),
            icon = EntryActionIcons.merge,
            onClick = it,
        )
    }
    val actions = buildList {
        if (onDetailsClicked != null) {
            add(
                ItemAction(
                    label = stringResource(MR.strings.action_details),
                    icon = MaterialSymbols.Rounded.Info,
                    onClick = onDetailsClicked,
                ),
            )
        }
        if (onChangeCategoryClicked != null) {
            add(
                ItemAction(
                    label = stringResource(MR.strings.action_move_category),
                    icon = MaterialSymbols.AutoMirroredRounded.Label,
                    onClick = onChangeCategoryClicked,
                ),
            )
        }
        if (onPinClicked != null) {
            add(
                ItemAction(
                    label = stringResource(if (pinSelection) MR.strings.action_pin else MR.strings.action_unpin),
                    icon = if (pinSelection) MaterialSymbols.Rounded.Keep else MaterialSymbols.RoundedFilled.Keep,
                    onClick = onPinClicked,
                ),
            )
        }
        if (merge != null && onDetailsClicked == null) add(merge)
        if (onMarkAsReadClicked != null) {
            add(
                ItemAction(
                    label = stringResource(markAsReadLabel),
                    icon = MaterialSymbols.Rounded.DoneAll,
                    onClick = onMarkAsReadClicked,
                ),
            )
        }
        if (onMarkAsUnreadClicked != null) {
            add(
                ItemAction(
                    label = stringResource(markAsUnreadLabel),
                    icon = MaterialSymbols.Rounded.RemoveDone,
                    onClick = onMarkAsUnreadClicked,
                ),
            )
        }
        if (onDownloadClicked != null) {
            add(
                ItemAction(
                    label = stringResource(MR.strings.action_download),
                    icon = MaterialSymbols.Rounded.Download,
                    choices = downloadChoices(onDownloadClicked, bookmarkedDownloadsSupported, downloadPresentation),
                ),
            )
        }
    }
    val updates = buildList {
        if (onCheckForUpdatesClicked != null) {
            add(
                ItemAction(
                    label = stringResource(MR.strings.check_for_updates),
                    icon = MaterialSymbols.Rounded.Refresh,
                    onClick = onCheckForUpdatesClicked,
                ),
            )
        }
        add(
            ItemAction(
                label = stringResource(MR.strings.action_updates_choices),
                icon = MaterialSymbols.Rounded.Update,
                onClick = onUpdatesClicked,
            ),
        )
    }
    val moves = buildList {
        // Details takes its place in the bar, which has no room for both on a phone
        if (merge != null && onDetailsClicked != null) add(merge)
        if (onMoveToProfileClicked != null) {
            add(
                ItemAction(
                    label = stringResource(MR.strings.move_entries_action),
                    icon = MaterialSymbols.Rounded.Person,
                    onClick = onMoveToProfileClicked,
                ),
            )
        }
        if (onMigrateClicked != null) {
            add(
                ItemAction(
                    label = stringResource(MR.strings.action_migrate),
                    icon = MaterialSymbols.Rounded.SwapHoriz,
                    onClick = onMigrateClicked,
                ),
            )
        }
    }
    val removal = listOfNotNull(
        onDeleteDownloadsClicked?.let {
            ItemAction(
                label = stringResource(MR.strings.delete_downloads),
                icon = MaterialSymbols.Rounded.Delete,
                onClick = it,
            )
        },
        onRemoveClicked?.let {
            ItemAction(
                label = stringResource(MR.strings.remove_from_library),
                icon = MaterialSymbols.RoundedFilled.Favorite,
                onClick = it,
            )
        },
    )
    return SelectionActions(actions = actions, overflow = listOf(updates, moves, removal))
}
