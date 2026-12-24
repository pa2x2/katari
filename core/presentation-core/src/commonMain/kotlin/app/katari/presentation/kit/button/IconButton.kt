package app.katari.presentation.kit.button

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.size
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledIconToggleButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import app.katari.presentation.kit.content.Icon
import app.katari.presentation.kit.content.Spin
import app.katari.presentation.kit.content.SpinningIcon
import app.katari.presentation.kit.content.TwinklingIcon
import app.katari.presentation.kit.content.progressReading
import app.katari.presentation.kit.feedback.HoverTooltip
import app.katari.presentation.kit.focus.rememberControlInteractions
import app.katari.presentation.kit.pointer.clickTarget
import app.katari.presentation.kit.selection.secondaryClick
import app.katari.presentation.kit.shortcut.KeyboardShortcut
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.LocalContentColor
import app.katari.presentation.kit.theme.color
import app.katari.presentation.kit.material.IconButton as LongPressIconButton

/** Emphasis of an icon button; [Standard] is a bare icon, as in app bars and rows. */
enum class IconButtonStyle { Standard, Filled, Tonal, Outlined }

/** Touch target of an icon button; [Large] is for controls over full-screen media. The icon stays the same size. */
enum class IconButtonSize { Standard, Large }

/**
 * An icon button. In a window worked with a mouse, hovering it shows [contentDescription] as its tooltip, with the keys
 * of [shortcut], the shortcut that does what the button does, unless the button already sits in a tooltip, such as an
 * app bar action's.
 *
 * [badge] pins a mark to the icon: a count of what waits behind the button, such as filters that are on, or a dot for
 * something new to look at, such as settings another device changed.
 *
 * [spin] turns the icon for as long as the work it stands for runs, the way the icon's arrows point. With [arrows],
 * drawn over [icon], only they turn, such as sync's arrows inside its still cloud. An icon of separate stars shows its
 * work with [twinkle] instead, which glints them in turn, such as the reader's upscaling sparkle while a page upscales.
 *
 * Disabled, the icon dims whatever its [tone], such as Previous and Next over a video while another episode opens.
 *
 * [showsProgress] marks a [contentDescription] that follows work under way, such as sync's status icon with a sync's
 * percent: the tooltip shows every change, while accessibility services read it as it was moments ago
 * ([progressReading]).
 *
 * [onLongClick] gives a long press a second action, such as sync's status icon syncing at once where a tap opens the
 * Sync page, which a right-click does too; [onLongClickLabel] names it to accessibility services.
 *
 * With [repeatWhileHeld], [onClick] acts as soon as the button is pressed, and again and again while it is held, faster
 * the longer it is, for a button that steps a value, such as the player's subtitle timing. It takes no [onLongClick].
 */
@Composable
fun IconButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: IconButtonStyle = IconButtonStyle.Standard,
    size: IconButtonSize = IconButtonSize.Standard,
    tone: ContentTone = ContentTone.Inherit,
    enabled: Boolean = true,
    badge: ButtonBadge? = null,
    shortcut: KeyboardShortcut? = null,
    spin: Spin? = null,
    arrows: ImageVector? = null,
    twinkle: Boolean = false,
    onLongClick: (() -> Unit)? = null,
    onLongClickLabel: String? = null,
    repeatWhileHeld: Boolean = false,
    showsProgress: Boolean = false,
) {
    require(!repeatWhileHeld || onLongClick == null) { "A button that repeats while held has no long press" }
    require(!twinkle || spin == null) { "An icon either turns or twinkles" }
    val pressSource = rememberControlInteractions()
    val sizedModifier = when (size) {
        IconButtonSize.Standard -> modifier
        IconButtonSize.Large -> modifier.size(KatariTheme.sizes.touchTargetLarge)
    }.clickTarget(enabled)
        .then(if (badge != null) Modifier.badgeSemantics(badge) else Modifier)
        .then(if (repeatWhileHeld) Modifier.repeatWhileHeld(enabled, pressSource, onClick) else Modifier)
        .then(if (onLongClick != null) Modifier.secondaryClick(enabled, onLongClick) else Modifier)
    // Squares off while pressed
    val shapes = IconButtonDefaults.shapes()
    val toneDimmed = !enabled && tone != ContentTone.Inherit && tone != ContentTone.Original
    val spoken = contentDescription?.let { if (showsProgress) progressReading(it) else it }
    val content: @Composable () -> Unit = {
        // A tone replaces the content colour the button dims when disabled, so a disabled toned icon dims its tone.
        val iconTone = if (toneDimmed) ContentTone.Inherit else tone
        val glyph: @Composable () -> Unit = {
            if (twinkle) TwinklingIcon(icon, spoken, iconTone) else SpinningIcon(icon, spoken, spin, arrows, iconTone)
        }
        if (toneDimmed) {
            CompositionLocalProvider(LocalContentColor provides KatariTheme.colors.disabled(tone.color()), glyph)
        } else {
            glyph()
        }
    }
    HoverTooltip(contentDescription, shortcut = shortcut) {
        BadgedButton(badge) {
            if (onLongClick != null) {
                // Material's icon buttons take no long press, so one that has it is the kit's fork of them
                val interactionSource = remember { MutableInteractionSource() }
                LongPressIconButton(
                    onClick = onClick,
                    onLongClick = onLongClick,
                    onLongClickLabel = onLongClickLabel,
                    shape = pressMorphShape(interactionSource),
                    colors = when (style) {
                        IconButtonStyle.Standard -> IconButtonDefaults.iconButtonColors()
                        IconButtonStyle.Filled -> IconButtonDefaults.filledIconButtonColors()
                        IconButtonStyle.Tonal -> IconButtonDefaults.filledTonalIconButtonColors()
                        IconButtonStyle.Outlined -> IconButtonDefaults.outlinedIconButtonColors()
                    },
                    border = if (style == IconButtonStyle.Outlined) {
                        IconButtonDefaults.outlinedIconButtonBorder(enabled)
                    } else {
                        null
                    },
                    interactionSource = interactionSource,
                    modifier = sizedModifier,
                    enabled = enabled,
                    content = content,
                )
            } else {
                when (style) {
                    IconButtonStyle.Standard -> androidx.compose.material3.IconButton(
                        onClick = onClick,
                        shapes = shapes,
                        modifier = sizedModifier,
                        enabled = enabled,
                        interactionSource = pressSource,
                        content = content,
                    )
                    IconButtonStyle.Filled -> FilledIconButton(
                        onClick = onClick,
                        shapes = shapes,
                        modifier = sizedModifier,
                        enabled = enabled,
                        interactionSource = pressSource,
                        content = content,
                    )
                    IconButtonStyle.Tonal -> FilledTonalIconButton(
                        onClick = onClick,
                        shapes = shapes,
                        modifier = sizedModifier,
                        enabled = enabled,
                        interactionSource = pressSource,
                        content = content,
                    )
                    IconButtonStyle.Outlined -> OutlinedIconButton(
                        onClick = onClick,
                        shapes = shapes,
                        modifier = sizedModifier,
                        enabled = enabled,
                        interactionSource = pressSource,
                        content = content,
                    )
                }
            }
        }
    }
}

/**
 * An icon button that stays on while [checked]; [checkedIcon] replaces [icon] when it does. A [filled] one also turns
 * from a circle into a rounded square, such as the notes editor's bold and italic. It shows a tooltip on hover as
 * [IconButton] does.
 */
@Composable
fun IconToggleButton(
    icon: ImageVector,
    contentDescription: String?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    checkedIcon: ImageVector = icon,
    filled: Boolean = false,
    enabled: Boolean = true,
) {
    val content: @Composable () -> Unit = {
        Icon(if (checked) checkedIcon else icon, contentDescription)
    }
    val pointerModifier = modifier.clickTarget(enabled)
    HoverTooltip(contentDescription) {
        if (filled) {
            FilledIconToggleButton(
                checked = checked,
                onCheckedChange = onCheckedChange,
                shapes = IconButtonDefaults.toggleableShapes(),
                modifier = pointerModifier,
                enabled = enabled,
                interactionSource = rememberControlInteractions(),
                content = content,
            )
        } else {
            androidx.compose.material3.IconToggleButton(
                checked = checked,
                onCheckedChange = onCheckedChange,
                modifier = pointerModifier,
                enabled = enabled,
                interactionSource = rememberControlInteractions(),
                colors = IconButtonDefaults.iconToggleButtonColors(),
                content = content,
            )
        }
    }
}
