package eu.kanade.presentation.entry.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import app.katari.icons.custommaterialsymbols.CustomMaterialSymbols
import app.katari.icons.custommaterialsymbols.rounded.DonePrevious
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.BookmarkAdd
import app.katari.icons.materialsymbols.rounded.BookmarkRemove
import app.katari.icons.materialsymbols.rounded.Delete
import app.katari.icons.materialsymbols.rounded.Devices
import app.katari.icons.materialsymbols.rounded.DoneAll
import app.katari.icons.materialsymbols.rounded.Download
import app.katari.icons.materialsymbols.rounded.RemoveDone
import app.katari.presentation.kit.navigation.SelectionActionBar
import app.katari.presentation.kit.selection.ItemAction
import app.katari.presentation.kit.selection.SelectionActions
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.sync.ui.download.DownloadElsewhereRequest
import app.katari.sync.ui.download.LocalDownloadElsewhere
import app.katari.sync.ui.download.label
import dev.icerock.moko.resources.StringResource
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * The bar of actions on selected chapters or episodes, as an entry's chapter list and Updates show it. [overEndPane] says
 * the list is the end one of two panes.
 */
@Composable
fun EntryBottomActionMenu(
    visible: Boolean,
    actions: SelectionActions,
    modifier: Modifier = Modifier,
    overEndPane: Boolean = false,
) {
    val motion = KatariTheme.motion
    AnimatedVisibility(
        visible = visible,
        enter = expandVertically(motion.move(), expandFrom = Alignment.Bottom),
        exit = shrinkVertically(motion.move(), shrinkTowards = Alignment.Bottom),
    ) {
        SelectionActionBar(actions = actions, modifier = modifier, overEndPane = overEndPane)
    }
}

/**
 * The actions on selected chapters or episodes, for their bar and for their rows' right-click menus. Asking another
 * device to download them ([downloadElsewhere]) sits behind More, and [onDownloadElsewhereOpened] ends the selection.
 * [workActions] start each kind of background work on them, after Download; [workOverflow], such as deleting a kind's
 * results, sits behind More.
 */
@Composable
fun chapterSelectionActions(
    onBookmarkClicked: (() -> Unit)? = null,
    onRemoveBookmarkClicked: (() -> Unit)? = null,
    onMarkAsReadClicked: (() -> Unit)? = null,
    onMarkAsUnreadClicked: (() -> Unit)? = null,
    bookmarkLabel: StringResource = MR.strings.action_bookmark,
    removeBookmarkLabel: StringResource = MR.strings.action_remove_bookmark,
    markAsReadLabel: StringResource = MR.strings.action_mark_as_read,
    markAsUnreadLabel: StringResource = MR.strings.action_mark_as_unread,
    markPreviousAsReadLabel: StringResource = MR.strings.action_mark_previous_as_read,
    onMarkPreviousAsReadClicked: (() -> Unit)? = null,
    onDownloadClicked: (() -> Unit)? = null,
    onDeleteClicked: (() -> Unit)? = null,
    deletesSeveral: Boolean = false,
    workActions: List<ItemAction> = emptyList(),
    workOverflow: List<ItemAction> = emptyList(),
    downloadElsewhere: DownloadElsewhereRequest? = null,
    onDownloadElsewhereOpened: () -> Unit = {},
): SelectionActions {
    val actions = listOfNotNull(
        onBookmarkClicked?.let {
            ItemAction(stringResource(bookmarkLabel), MaterialSymbols.Rounded.BookmarkAdd, it)
        },
        onRemoveBookmarkClicked?.let {
            ItemAction(stringResource(removeBookmarkLabel), MaterialSymbols.Rounded.BookmarkRemove, it)
        },
        onMarkAsReadClicked?.let {
            ItemAction(stringResource(markAsReadLabel), MaterialSymbols.Rounded.DoneAll, it)
        },
        onMarkAsUnreadClicked?.let {
            ItemAction(stringResource(markAsUnreadLabel), MaterialSymbols.Rounded.RemoveDone, it)
        },
        onMarkPreviousAsReadClicked?.let {
            ItemAction(stringResource(markPreviousAsReadLabel), CustomMaterialSymbols.Rounded.DonePrevious, it)
        },
        onDownloadClicked?.let {
            ItemAction(stringResource(MR.strings.action_download), MaterialSymbols.Rounded.Download, it)
        },
    ) + workActions + listOfNotNull(
        onDeleteClicked?.let {
            ItemAction(stringResource(deleteDownloadsLabel(deletesSeveral)), MaterialSymbols.Rounded.Delete, it)
        },
    )
    val elsewhere = LocalDownloadElsewhere.current
    val overflow = listOfNotNull(
        downloadElsewhere?.let { request ->
            elsewhere?.offer(request.entryIds)?.let { offer ->
                ItemAction(
                    label = offer.label(),
                    icon = MaterialSymbols.Rounded.Devices,
                    onClick = {
                        elsewhere.open(request, anchor = null)
                        onDownloadElsewhereOpened()
                    },
                )
            }
        },
    ) + workOverflow
    return SelectionActions(actions = actions, overflow = listOf(overflow))
}
