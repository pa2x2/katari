package app.katari.presentation.kit.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.MoreVert
import app.katari.presentation.kit.button.ButtonBadge
import app.katari.presentation.kit.button.IconButton
import app.katari.presentation.kit.content.Spin
import app.katari.presentation.kit.feedback.Tooltip
import app.katari.presentation.kit.menu.CheckMenuItem
import app.katari.presentation.kit.menu.DropdownMenu
import app.katari.presentation.kit.menu.DropdownMenuDivider
import app.katari.presentation.kit.menu.DropdownMenuItem
import app.katari.presentation.kit.sheet.Popover
import app.katari.presentation.kit.sheet.PopoverAnchor
import app.katari.presentation.kit.sheet.popoverAnchor
import app.katari.presentation.kit.shortcut.KeyboardShortcut
import app.katari.presentation.kit.shortcut.KeyboardShortcutHandler
import app.katari.presentation.kit.theme.ContentTone
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * Icon actions first, each with a tooltip that names its shortcut; overflow actions collect in one "More" menu at the
 * end. An action's shortcut runs it while the actions are shown. In an app bar, icon actions the bar has no room for
 * move into that menu from the end of the list, above the overflow actions, and what they open anchors to the menu's
 * button.
 */
@Composable
fun AppBarActions(actions: List<AppBar.AppBarAction>) {
    actions.forEach { action ->
        when (action) {
            is AppBar.Action -> action.shortcut?.let {
                KeyboardShortcutHandler(it, enabled = action.enabled, onTrigger = action.onClick)
            }
            is AppBar.OverflowAction -> action.shortcut?.let {
                KeyboardShortcutHandler(it, onTrigger = action.onClick)
            }
        }
    }

    val folds = LocalFoldsAppBarActions.current
    val fold = remember { AppBarActionFold() }
    val iconActions = actions.filterIsInstance<AppBar.Action>()
    val overflowActions = actions.filterIsInstance<AppBar.OverflowAction>()
    val foldedCount = if (folds) fold.folded.coerceAtMost(iconActions.size) else 0
    val foldedActions = iconActions.takeLast(foldedCount)

    // A menu anchors to its parent layout, so each one shares a Box with its button rather than anchoring to the
    // whole actions row. A folded action's button isn't placed, so its menu and popover move to the overflow button.
    iconActions.forEachIndexed { index, action ->
        val folded = index >= iconActions.size - foldedCount
        val anchor = action.anchor?.takeUnless { folded }
        Box(
            modifier = Modifier
                .then(
                    if (folds) {
                        Modifier.appBarActionSlot(
                            AppBarActionSlot(fold, isOverflow = false, menuHasActions = false),
                        )
                    } else {
                        Modifier
                    },
                )
                .then(anchor?.let { Modifier.popoverAnchor(it) } ?: Modifier),
        ) {
            ActionButton(action)
            if (!folded) action.menu?.invoke()
        }
    }

    if (overflowActions.isNotEmpty() || (folds && iconActions.isNotEmpty())) {
        var showMenu by remember { mutableStateOf(false) }
        val slot = AppBarActionSlot(fold, isOverflow = true, menuHasActions = overflowActions.isNotEmpty())
        Box(
            modifier = foldedActions.mapNotNull { it.anchor }.fold(
                if (folds) Modifier.appBarActionSlot(slot) else Modifier,
            ) { modifier, anchor -> modifier.popoverAnchor(anchor) },
        ) {
            val description = stringResource(MR.strings.action_menu_overflow_description)
            Tooltip(description) {
                IconButton(
                    icon = MaterialSymbols.Rounded.MoreVert,
                    contentDescription = description,
                    onClick = { showMenu = !showMenu },
                    modifier = Modifier.testTag(OVERFLOW_TEST_TAG),
                )
            }
            DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                foldedActions.forEach { action ->
                    val checked = action.checked
                    if (checked == null) {
                        DropdownMenuItem(
                            label = action.title,
                            onClick = action.onClick,
                            icon = action.icon,
                            enabled = action.enabled,
                        )
                    } else {
                        CheckMenuItem(
                            label = action.title,
                            checked = checked,
                            onCheckedChange = { action.onClick() },
                            icon = action.icon,
                            enabled = action.enabled,
                            // Like the button it stands for, it acts once: a toggle may change which actions there
                            // are, and the menu, which lists them by how many folded, would show the wrong ones
                            closesMenu = true,
                        )
                    }
                }
                if (foldedActions.isNotEmpty() && overflowActions.isNotEmpty()) DropdownMenuDivider()
                overflowActions.forEachIndexed { index, action ->
                    if (index > 0 && overflowActions[index - 1].group != action.group) DropdownMenuDivider()
                    val checked = action.checked
                    if (checked == null) {
                        DropdownMenuItem(
                            label = action.title,
                            onClick = action.onClick,
                            icon = action.icon,
                            selected = action.selected,
                        )
                    } else {
                        CheckMenuItem(
                            label = action.title,
                            checked = checked,
                            onCheckedChange = { action.onClick() },
                            icon = action.icon,
                        )
                    }
                }
            }
            foldedActions.forEach { it.menu?.invoke() }
        }
    }
}

/**
 * [action] as an icon button with a tooltip naming it and its shortcut, wherever it shows: an app bar or the dock. An
 * action with a long press of its own shows the tooltip only on hover, since a touch long press would show it too.
 */
@Composable
internal fun ActionButton(action: AppBar.Action) {
    val state = action.checked?.let { stringResource(if (it) MR.strings.on else MR.strings.off) }
    val button: @Composable () -> Unit = {
        IconButton(
            icon = action.icon,
            contentDescription = action.title,
            onClick = action.onClick,
            modifier = state?.let { Modifier.semantics { stateDescription = it } } ?: Modifier,
            tone = if (action.checked == true) ContentTone.Primary else action.tone,
            enabled = action.enabled,
            badge = action.badge,
            shortcut = action.shortcut,
            spin = action.spin,
            arrows = action.arrows,
            onLongClick = action.longPress?.onLongClick,
            onLongClickLabel = action.longPress?.label,
            showsProgress = action.showsProgress,
        )
    }
    if (action.longPress != null) button() else Tooltip(action.title, shortcut = action.shortcut, content = button)
}

/**
 * UI automation, such as the showcase capture scenes, opens the overflow by this to reach an action that may sit either
 * among the icons or in the menu.
 */
private const val OVERFLOW_TEST_TAG = "app_bar_overflow"

sealed interface AppBar {
    sealed interface AppBarAction

    data class Action(
        val title: String,
        val icon: ImageVector,
        val onClick: () -> Unit,
        val tone: ContentTone = ContentTone.Inherit,
        val enabled: Boolean = true,
        /**
         * Whether what this action turns on and off, such as translations drawn on the page, is on; null for an action
         * that isn't a toggle. Its button shows on in the primary tone, and folded into the menu it is a check item.
         */
        val checked: Boolean? = null,
        val badge: ButtonBadge? = null,
        /** Turns the icon, the way its arrows point, while the work it stands for runs; null keeps it still. */
        val spin: Spin? = null,
        /** Arrows drawn over [icon] that turn alone while [spin] is set, such as sync's inside its cloud. */
        val arrows: ImageVector? = null,
        /** A dropdown anchored to this action's button; the caller owns its expanded state. */
        val menu: (@Composable () -> Unit)? = null,
        val shortcut: KeyboardShortcut? = null,
        val longPress: LongPress? = null,
        /** Marks this action's button for a [Popover] it opens, such as one a choice in its [menu] leads to. */
        val anchor: PopoverAnchor? = null,
        /**
         * Whether [title] follows work under way, such as sync's status icon with a sync's percent: accessibility
         * services read it as it was moments ago ([IconButton]'s `showsProgress`).
         */
        val showsProgress: Boolean = false,
    ) : AppBarAction

    /**
     * What a long press of an [Action]'s button does besides its tap, such as sync's status icon syncing at once;
     * [label] names it to accessibility services.
     */
    data class LongPress(val label: String, val onLongClick: () -> Unit)

    /**
     * An action in the app bar's overflow menu. Consecutive actions with the same [group] sit together, and a break
     * separates them from the next group, so related actions read as one set however many of them a screen shows.
     * [checked] makes it a check item that turns something on and off, such as a setting of what the screen shows;
     * null for a plain action. [selected] fills the one that holds now of actions that each choose a state, such as
     * whether the server keeps a title.
     */
    data class OverflowAction(
        val title: String,
        val onClick: () -> Unit,
        val icon: ImageVector,
        val group: Int = 0,
        val shortcut: KeyboardShortcut? = null,
        val checked: Boolean? = null,
        val selected: Boolean = false,
    ) : AppBarAction
}
