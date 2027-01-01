package app.katari.presentation.kit.dialog

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import app.katari.presentation.kit.content.Icon
import app.katari.presentation.kit.content.LinkText
import app.katari.presentation.kit.content.ProvideTextRole
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.field.isSoftKeyboardVisible
import app.katari.presentation.kit.layout.ApartFromScreen
import app.katari.presentation.kit.list.LocalInDialog
import app.katari.presentation.kit.list.LocalRowGroupFramed
import app.katari.presentation.kit.list.LocalRowInset
import app.katari.presentation.kit.navigation.LocalScreenMainAction
import app.katari.presentation.kit.pager.LocalScreenOpen
import app.katari.presentation.kit.sheet.LocalSheetColumns
import app.katari.presentation.kit.shortcut.KeyboardShortcutLayer
import app.katari.presentation.kit.surface.Surface
import app.katari.presentation.kit.surface.SurfaceContainer
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariSpacing
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.LocalContentColor
import app.katari.presentation.kit.theme.TextRole
import app.katari.presentation.kit.window.currentWindowLayout
import app.katari.presentation.kit.window.rememberFoldHalf
import app.katari.presentation.kit.window.surfaceWidths
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * A dialog or sheet button. [destructive] marks an action that deletes or discards something; [loading] one that is
 * already running, such as a password being checked.
 */
class DialogAction(
    val label: String,
    val onClick: () -> Unit,
    val enabled: Boolean = true,
    val destructive: Boolean = false,
    val loading: Boolean = false,
)

/**
 * The app's dialog: an optional [icon], a title, [content], and its actions (see [DialogActions]). Every dialog is
 * the window's width less a margin on each side, up to Material's maximum, whatever its content; while a vertical
 * fold is half-open, it is centred in one half and sized to it instead (see [rememberFoldHalf]). Use [ConfirmDialog]
 * when the content is a single message, and [ChoiceDialog] when it is a list of options. Rows in [content] drop their
 * side inset and row groups their card, since the dialog already insets and frames its content; choice rows fill while
 * selected instead. [titleAction] sits at the
 * title's end, such as a button that opens the guide. [learnMore] opens
 * the website's docs on what the content explains only in short, such as what stopping sync keeps; Learn more then
 * follows the content.
 */
@Composable
fun Dialog(
    onDismissRequest: () -> Unit,
    title: String?,
    confirm: DialogAction?,
    modifier: Modifier = Modifier,
    dismiss: DialogAction? = null,
    neutral: DialogAction? = null,
    icon: ImageVector? = null,
    titleAction: (@Composable () -> Unit)? = null,
    learnMore: (() -> Unit)? = null,
    properties: DialogProperties = DialogProperties(),
    content: (@Composable () -> Unit)? = null,
) {
    Dialog(
        onDismissRequest = onDismissRequest,
        title = title,
        confirm = confirm,
        maxWidth = currentWindowLayout().surfaceWidths.dialog,
        modifier = modifier,
        dismiss = dismiss,
        neutral = neutral,
        icon = icon,
        titleAction = titleAction,
        learnMore = learnMore,
        properties = properties,
        content = content,
    )
}

/**
 * A [Dialog] at most [maxWidth] wide, such as a [ChoiceDialog] widened to a panel for its options. With
 * [onlyContentWhileTyping], [content] has the dialog to itself while [typingLeavesLittleRoom], and offers [confirm].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun Dialog(
    onDismissRequest: () -> Unit,
    title: String?,
    confirm: DialogAction?,
    maxWidth: Dp,
    modifier: Modifier = Modifier,
    dismiss: DialogAction? = null,
    neutral: DialogAction? = null,
    icon: ImageVector? = null,
    titleAction: (@Composable () -> Unit)? = null,
    learnMore: (() -> Unit)? = null,
    properties: DialogProperties = DialogProperties(),
    onlyContentWhileTyping: Boolean = false,
    content: (@Composable () -> Unit)? = null,
) {
    if (!LocalScreenOpen.current) return
    val half = rememberFoldHalf()
    val window = currentWindowLayout()
    val panel: @Composable () -> Unit = {
        ApartFromScreen {
            KeyboardShortcutLayer {
                DialogPanel(
                    title = title,
                    confirm = confirm,
                    dismiss = dismiss,
                    neutral = neutral,
                    icon = icon,
                    titleAction = titleAction,
                    learnMore = learnMore,
                    onlyContentWhileTyping = onlyContentWhileTyping,
                    content = content,
                )
            }
        }
    }
    if (half == null) {
        val bars = windowBars()
        BasicAlertDialog(
            onDismissRequest = onDismissRequest,
            // The width is set here rather than as padding inside a full-width window, so a tap in the margin is
            // outside the dialog and dismisses it.
            modifier = modifier
                .width(dialogWidth(window.size.width - bars.width, maxWidth))
                .heightIn(max = window.size.height - bars.height),
            properties = kitDialogProperties(base = properties),
            content = panel,
        )
    } else {
        // The platform centres a dialog's content in the window, so a dialog kept to one half of the fold fills the
        // window itself, places the panel and takes over taps outside it.
        androidx.compose.ui.window.Dialog(
            onDismissRequest = onDismissRequest,
            properties = kitDialogProperties(
                base = properties,
                dismissOnClickOutside = false,
                fitsSystemWindows = false,
            ),
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                OutsideTapArea(enabled = properties.dismissOnClickOutside, onTap = onDismissRequest)
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .absoluteOffset(x = half.left)
                        .width(half.width)
                        .windowInsetsPadding(WindowInsets.systemBars.union(WindowInsets.ime)),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(modifier = modifier.width(dialogWidth(half.width, maxWidth))) {
                        panel()
                    }
                }
            }
        }
    }
}

/** The room around a dialog's content, for a dialog as wide as something in it needs. */
internal val DialogPadding: Dp
    @Composable get() = KatariTheme.spacing.xl

@Composable
private fun DialogPanel(
    title: String?,
    confirm: DialogAction?,
    dismiss: DialogAction?,
    neutral: DialogAction?,
    icon: ImageVector?,
    titleAction: (@Composable () -> Unit)?,
    learnMore: (() -> Unit)?,
    onlyContentWhileTyping: Boolean,
    content: (@Composable () -> Unit)?,
) {
    val spacing = KatariTheme.spacing
    val onlyContent = onlyContentWhileTyping && typingLeavesLittleRoom()
    Surface(container = SurfaceContainer.High, shape = KatariTheme.shapes.extraLarge) {
        Column(modifier = Modifier.padding(if (onlyContent) spacing.l else DialogPadding)) {
            if (icon != null && !onlyContent) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.padding(bottom = spacing.l),
                    tone = if (confirm?.destructive == true) ContentTone.Error else ContentTone.Secondary,
                )
            }
            if (title != null && !onlyContent) {
                DialogTitle(title, action = titleAction)
            }
            if (content != null) {
                Box(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .padding(top = if (title != null && !onlyContent) spacing.l else KatariTheme.sizes.none),
                ) {
                    CompositionLocalProvider(
                        LocalContentColor provides KatariTheme.colors.onSurfaceVariant,
                        LocalRowInset provides KatariTheme.sizes.none,
                        LocalRowGroupFramed provides false,
                        LocalInDialog provides true,
                        LocalDialogConfirm provides confirm,
                        LocalSheetColumns provides 1,
                    ) {
                        ProvideTextRole(TextRole.Body, content)
                    }
                }
            }
            if (learnMore != null && !onlyContent) {
                LinkText(
                    text = stringResource(MR.strings.action_learn_more),
                    onClick = learnMore,
                    modifier = Modifier.padding(top = spacing.m),
                )
            }
            if (!onlyContent && (confirm != null || dismiss != null || neutral != null)) {
                DialogActions(
                    confirm = confirm,
                    dismiss = dismiss,
                    neutral = neutral,
                    modifier = Modifier.padding(top = spacing.xl),
                )
            }
        }
    }
}

/**
 * Whether the on-screen keyboard is open in a window so short, as a phone's held sideways, that a dialog typed in has
 * room for little more than the field.
 */
@Composable
internal fun typingLeavesLittleRoom(): Boolean = isSoftKeyboardVisible() && currentWindowLayout().isShort

/** How much of the window the system bars and a camera cutout take, which a dialog's own window leaves out. */
@Composable
private fun windowBars(): DpSize {
    val direction = LocalLayoutDirection.current
    val bars = WindowInsets.systemBars.union(WindowInsets.displayCutout).asPaddingValues()
    return DpSize(
        width = bars.calculateLeftPadding(direction) + bars.calculateRightPadding(direction),
        height = bars.calculateTopPadding() + bars.calculateBottomPadding(),
    )
}

/** The space less a margin on each side, up to [maxWidth]. */
private fun dialogWidth(available: Dp, maxWidth: Dp): Dp = minOf(available - DialogMargin * 2, maxWidth)

/**
 * Asks to confirm one action. [destructive] marks an action that deletes or discards something; [learnMore] is as
 * [Dialog]'s.
 */
@Composable
fun ConfirmDialog(
    title: String,
    text: String?,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    destructive: Boolean = false,
    confirmEnabled: Boolean = true,
    dismissLabel: String = stringResource(MR.strings.action_cancel),
    icon: ImageVector? = null,
    learnMore: (() -> Unit)? = null,
) {
    Dialog(
        onDismissRequest = onDismissRequest,
        title = title,
        confirm = DialogAction(confirmLabel, onConfirm, enabled = confirmEnabled, destructive = destructive),
        modifier = modifier,
        dismiss = DialogAction(dismissLabel, onDismissRequest),
        icon = icon,
        learnMore = learnMore,
        content = text?.let { { Text(it) } },
    )
}

@Composable
private fun DialogTitle(title: String, action: (@Composable () -> Unit)?) {
    if (action == null) {
        Text(text = title, role = TextRole.SheetTitle)
    } else {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, modifier = Modifier.weight(1f), role = TextRole.SheetTitle)
            action()
        }
    }
}

/** The open dialog's confirm action, which a single-line text field in it runs from the keyboard's Done key. */
internal val LocalDialogConfirm = compositionLocalOf<DialogAction?> { null }

/**
 * [content] in a surface of its own, such as a sheet or popover, which may be opened from a dialog's or a screen's
 * content and so composes under it: it lays its rows out as anywhere else rather than flat and edge to edge as the
 * dialog does, and a text field in it doesn't run the dialog's confirm action or the screen's main action.
 */
@Composable
internal fun ApartFromDialog(content: @Composable () -> Unit) {
    CompositionLocalProvider(
        LocalRowInset provides KatariSpacing.rowInset,
        LocalRowGroupFramed provides true,
        LocalInDialog provides false,
        LocalDialogConfirm provides null,
        LocalScreenMainAction provides null,
        content = content,
    )
}

private val DialogMargin = 24.dp
