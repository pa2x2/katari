package app.katari.presentation.kit.menu

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.selection.DisableSelection
import androidx.compose.material3.MenuDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.PopupProperties
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.automirroredrounded.ArrowRight
import app.katari.icons.materialsymbols.rounded.Error
import app.katari.icons.materialsymbols.rounded.RadioButtonChecked
import app.katari.icons.materialsymbols.rounded.RadioButtonUnchecked
import app.katari.presentation.kit.automation.exposeTestTags
import app.katari.presentation.kit.content.Icon
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.control.Checkbox
import app.katari.presentation.kit.layout.ApartFromScreen
import app.katari.presentation.kit.pointer.clickTarget
import app.katari.presentation.kit.shortcut.KeyboardShortcutLayer
import app.katari.presentation.kit.surface.HorizontalDivider
import app.katari.presentation.kit.surface.OnContainerFill
import app.katari.presentation.kit.surface.OnSelectionFill
import app.katari.presentation.kit.surface.SurfaceContainer
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource
import androidx.compose.material3.DropdownMenu as MaterialDropdownMenu
import androidx.compose.material3.DropdownMenuItem as MaterialDropdownMenuItem

/**
 * A menu of items, such as [DropdownMenuItem]s, opened from a button. Every app menu has the same width, so menus
 * opened from neighbouring buttons line up, until an item needs more, as large text or a shortcut's keys do. [wide]
 * gives that room at once to menus whose items carry their own actions, such as saved presets that can each be edited
 * and deleted. Picking an item closes the menu, so callers only act on the pick; check and radio items keep it open to
 * set several.
 */
@Composable
fun DropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    offset: DpOffset = DpOffset.Zero,
    focusable: Boolean = true,
    wide: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    MaterialDropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        // The menu is a popup, a window of its own, so the app root's exposure of test tags doesn't reach its items.
        modifier = modifier
            .widthIn(if (wide) WideMenuWidth else MenuWidth, WideMenuWidth)
            .exposeTestTags()
            .testTag(DROPDOWN_MENU_TEST_TAG),
        offset = offset,
        shape = KatariTheme.shapes.medium,
        containerColor = KatariTheme.colors.surfaceContainerHigh,
        // A clipped popup is positioned within the window's visible frame, which excludes the system bars, while its
        // anchor is measured from the edge-to-edge window's top. Material then thinks a menu opened from the dock has
        // no room above it and pins it to the window bottom, detached from the item.
        properties = PopupProperties(focusable = focusable, clippingEnabled = false),
        tonalElevation = MenuDefaults.TonalElevation,
        shadowElevation = MenuDefaults.ShadowElevation,
        border = null,
    ) {
        // The menu is a window apart from the screen, so a list in it has none of the screen's side room to clear
        ApartFromScreen {
            CompositionLocalProvider(LocalDismissMenu provides onDismissRequest) {
                // A menu opened over selectable text, such as a reader's, would otherwise give the text's selection
                // its items, which it can't place: they are in the popup's own window, and a press on one crashes
                DisableSelection {
                    KeyboardShortcutLayer(focusable = focusable) {
                        OnContainerFill(SurfaceContainer.High) { Column { content() } }
                    }
                }
            }
        }
    }
}

// UI automation, such as the showcase capture scenes, looks for an item inside the open menu by this, apart from the
// screen behind it, which may show the same text.
private const val DROPDOWN_MENU_TEST_TAG = "dropdown_menu"

/** Closes the menu the current content sits in, so a submenu can close its parent along with itself. */
private val LocalDismissMenu = staticCompositionLocalOf<() -> Unit> { {} }

/**
 * [trailing] holds a control or short label at the item's end, such as a delete button or "Retry". [supportingLabel]
 * adds a second line that tells similar items apart, such as where a feed comes from; [leading] replaces [icon] with an
 * image of the item itself, such as a source's icon. [selected] fills the item that is current, such as the open tab.
 */
@Composable
fun DropdownMenuItem(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    supportingLabel: String? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    selected: Boolean = false,
) {
    MenuItem(label, onClick, modifier, icon, enabled, supportingLabel, leading, trailing, selected, closesMenu = true)
}

@Composable
private fun MenuItem(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    supportingLabel: String? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    selected: Boolean = false,
    closesMenu: Boolean,
    supportingLines: Int = 1,
) {
    val dismissMenu = LocalDismissMenu.current
    MaterialDropdownMenuItem(
        text = {
            OnSelectionFill(selected) {
                if (supportingLabel == null) {
                    Text(label)
                } else {
                    Column(Modifier.padding(vertical = KatariTheme.spacing.xs)) {
                        Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            supportingLabel,
                            role = TextRole.Supporting,
                            maxLines = supportingLines,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        },
        onClick = {
            onClick()
            if (closesMenu) dismissMenu()
        },
        modifier = modifier
            .padding(horizontal = KatariTheme.spacing.xs)
            .clip(KatariTheme.shapes.small)
            .clickTarget(enabled)
            .then(if (selected) Modifier.background(KatariTheme.colors.selected) else Modifier),
        leadingIcon = (leading ?: icon?.let { { Icon(imageVector = it, contentDescription = null) } })
            ?.let { { OnSelectionFill(selected, it) } },
        trailingIcon = trailing?.let { { OnSelectionFill(selected, it) } },
        enabled = enabled,
    )
}

/**
 * An item that turns something on and off, with a check at its end. It keeps the menu open, so several can be changed
 * at once, unless [closesMenu]: an item whose change reshapes the menu it is in, such as an app bar toggle folded into
 * ⋮ that adds or removes the actions beside it, closes it like a plain item. [supportingLabel] adds a second line that
 * says what turning it on does, such as what incognito mode doesn't keep.
 */
@Composable
fun CheckMenuItem(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    supportingLabel: String? = null,
    closesMenu: Boolean = false,
) {
    MenuItem(
        label = label,
        onClick = { onCheckedChange(!checked) },
        modifier = modifier,
        icon = icon,
        enabled = enabled,
        supportingLabel = supportingLabel,
        trailing = { Checkbox(checked = checked, onCheckedChange = null) },
        closesMenu = closesMenu,
        // It explains rather than names, so cutting it off could lose the point
        supportingLines = 2,
    )
}

/** One option of a set where only one can be chosen, such as a sort order, marked while [selected]. */
@Composable
fun RadioMenuItem(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    MenuItem(
        label = label,
        onClick = onClick,
        modifier = modifier,
        closesMenu = false,
        trailing = {
            if (selected) {
                Icon(
                    imageVector = MaterialSymbols.Rounded.RadioButtonChecked,
                    contentDescription = stringResource(MR.strings.selected),
                    tone = ContentTone.Primary,
                )
            } else {
                Icon(
                    imageVector = MaterialSymbols.Rounded.RadioButtonUnchecked,
                    contentDescription = stringResource(MR.strings.not_selected),
                )
            }
        },
    )
}

/**
 * What went wrong with the item a menu is for, above the actions that deal with it, such as why a chapter's download
 * failed over Retry and Cancel. It isn't picked. [title] says what [text] is about where the item alone doesn't, such
 * as how many of a group's chapters failed. A problem outside a menu is a `NoticeCard`.
 */
@Composable
fun DropdownMenuProblem(text: String, modifier: Modifier = Modifier, title: String? = null) {
    Row(
        modifier = modifier.padding(horizontal = KatariTheme.spacing.l, vertical = KatariTheme.spacing.s),
        horizontalArrangement = Arrangement.spacedBy(KatariTheme.spacing.m),
    ) {
        Icon(imageVector = MaterialSymbols.Rounded.Error, contentDescription = null, tone = ContentTone.Error)
        // Centers the first line on the taller icon
        Column(Modifier.padding(top = KatariTheme.spacing.xs)) {
            if (title != null) Text(title)
            Text(
                text,
                role = if (title == null) null else TextRole.Supporting,
                maxLines = PROBLEM_MAX_LINES,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** The break between groups of related items in one menu, such as a list of feeds and the actions that manage them. */
@Composable
fun DropdownMenuDivider(modifier: Modifier = Modifier) {
    HorizontalDivider(modifier.padding(horizontal = KatariTheme.spacing.l, vertical = KatariTheme.spacing.xs))
}

/**
 * An item that opens a submenu. [children] receives a callback for an item that was picked: it closes the submenu and
 * the menu it opened from. Dismissing the submenu by tapping outside or going back only closes the submenu.
 */
@Composable
fun NestedMenuItem(
    label: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    children: @Composable ColumnScope.(close: () -> Unit) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val dismissParent = LocalDismissMenu.current
    val dismissSubmenu = { expanded = false }
    val close = {
        dismissSubmenu()
        dismissParent()
    }
    Box {
        MenuItem(
            label = label,
            onClick = { expanded = true },
            icon = icon,
            trailing = {
                Icon(imageVector = MaterialSymbols.AutoMirroredRounded.ArrowRight, contentDescription = null)
            },
            closesMenu = false,
        )
        DropdownMenu(expanded = expanded, onDismissRequest = dismissSubmenu, modifier = modifier) {
            CompositionLocalProvider(LocalDismissMenu provides close) { children(close) }
        }
    }
}

internal val MenuWidth = 196.dp
private val WideMenuWidth = 280.dp

// A source's error can be a whole page of text
private const val PROBLEM_MAX_LINES = 8
