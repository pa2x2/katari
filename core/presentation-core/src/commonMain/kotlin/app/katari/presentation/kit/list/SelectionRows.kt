package app.katari.presentation.kit.list

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.automirroredrounded.KeyboardArrowRight
import app.katari.icons.materialsymbols.rounded.CheckBoxOutlineBlank
import app.katari.icons.materialsymbols.roundedfilled.CheckBox
import app.katari.icons.materialsymbols.roundedfilled.DisabledByDefault
import app.katari.presentation.kit.content.Icon
import app.katari.presentation.kit.control.Checkbox
import app.katari.presentation.kit.control.RadioButton
import app.katari.presentation.kit.control.Switch
import app.katari.presentation.kit.surface.VerticalDivider
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.TriState
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * An on/off setting. The row's density picks the control: a trailing switch on screens, a leading checkbox in sheets.
 * The checkbox takes the place of [icon], or of [leading], a picture such as a profile's avatar, so a compact row shows
 * neither. [onDisabledClick] runs when the row is tapped
 * while disabled, such as to explain or fix why. With [onOpen], the setting also has a page of its own, such as a sync
 * area's list of settings: an arrow says the row opens it, and only the switch, set apart by a line, turns it on and
 * off. [setting] is the setting the row turns on and off, whose mark the app shows after the title ([SettingMarks]).
 * [preview] shows what the setting makes at the row's end, such as the colour a filter mixes; before the arrow of
 * [onOpen], also a button for something else of the setting's, such as a source's settings. [subtitleTone] and
 * [iconAlert] are as on [SettingsRow], for a subtitle that reports a state, such as a backup destination's last failure.
 */
@Composable
fun ToggleRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    icon: ImageVector? = null,
    leading: (@Composable () -> Unit)? = null,
    enabled: Boolean = true,
    titleSuffix: (@Composable () -> Unit)? = null,
    setting: Preference<*>? = null,
    onDisabledClick: (() -> Unit)? = null,
    onOpen: (() -> Unit)? = null,
    preview: (@Composable () -> Unit)? = null,
    subtitleTone: ContentTone = ContentTone.Inherit,
    iconAlert: Boolean = false,
) {
    val compact = LocalRowDensity.current == RowDensity.Compact
    if (onOpen != null && !compact) {
        SettingsRow(
            title = title,
            modifier = modifier,
            subtitle = subtitle,
            subtitleTone = subtitleTone,
            icon = icon,
            iconAlert = iconAlert,
            leading = leading,
            trailing = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    preview?.invoke()
                    Icon(
                        MaterialSymbols.AutoMirroredRounded.KeyboardArrowRight,
                        contentDescription = null,
                        modifier = Modifier.padding(end = KatariTheme.spacing.s),
                        tone = ContentTone.Secondary,
                    )
                    VerticalDivider(
                        Modifier
                            .padding(end = KatariTheme.spacing.l)
                            .height(KatariTheme.sizes.icon + KatariTheme.spacing.s),
                    )
                    Switch(
                        checked,
                        onCheckedChange = onCheckedChange,
                        modifier = Modifier.semantics {
                            contentDescription =
                                title
                        },
                        enabled = enabled,
                    )
                }
            },
            titleSuffix = titleSuffix,
            setting = setting,
            onClick = onOpen,
        )
        return
    }
    SettingsRow(
        title = title,
        modifier = modifier.semantics { toggleableState = ToggleableState(checked) },
        subtitle = subtitle,
        subtitleTone = subtitleTone,
        icon = icon,
        iconAlert = iconAlert,
        leading = if (compact) {
            { Checkbox(checked, onCheckedChange = null, enabled = enabled) }
        } else {
            leading
        },
        trailing = when {
            compact -> preview
            preview == null -> {
                { Switch(checked, onCheckedChange = null, enabled = enabled) }
            }
            else -> {
                {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(KatariTheme.spacing.l),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        preview()
                        Switch(checked, onCheckedChange = null, enabled = enabled)
                    }
                }
            }
        },
        titleSuffix = titleSuffix,
        setting = setting,
        enabled = enabled || onDisabledClick != null,
        role = if (compact) Role.Checkbox else Role.Switch,
        onClick = if (enabled) {
            { onCheckedChange(!checked) }
        } else {
            onDisabledClick
        },
    )
}

/**
 * One option of a set where only one can be chosen. [avatar] follows the radio button when the option is something
 * with one, such as a profile. [below] holds what the option shows under its text, such as the state of what it needs
 * and an action for it. [onLongClick] opens what can be done with an option the user made, such as editing or deleting
 * it.
 */
@Composable
fun ChoiceRow(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    enabled: Boolean = true,
    avatar: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    below: (@Composable () -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
) {
    SettingsRow(
        title = title,
        modifier = modifier.semantics { this.selected = selected },
        chosen = selected,
        subtitle = subtitle,
        leading = {
            RadioButton(selected, onClick = null, enabled = enabled)
            avatar?.invoke()
        },
        trailing = trailing,
        enabled = enabled,
        role = Role.RadioButton,
        onClick = onClick,
        onLongClick = onLongClick,
        below = below,
    )
}

/**
 * One item of a set where any number can be picked, such as filters or categories. [avatar] follows the checkbox when
 * the item is something with one, such as a profile.
 */
@Composable
fun CheckRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    subtitleTone: ContentTone = ContentTone.Inherit,
    enabled: Boolean = true,
    avatar: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    SettingsRow(
        title = title,
        modifier = modifier.semantics { toggleableState = ToggleableState(checked) },
        chosen = checked,
        subtitle = subtitle,
        subtitleTone = subtitleTone,
        leading = {
            Checkbox(checked, onCheckedChange = null, enabled = enabled)
            avatar?.invoke()
        },
        trailing = trailing,
        enabled = enabled,
        role = Role.Checkbox,
        onClick = { onCheckedChange(!checked) },
    )
}

/** A filter that can include, exclude or ignore what it names; each tap moves to the next state. */
@Composable
fun TriStateRow(
    title: String,
    state: TriState,
    onStateChange: ((TriState) -> Unit)?,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    enabled: Boolean = true,
) {
    val stateText = stringResource(
        when (state) {
            TriState.DISABLED -> MR.strings.tristate_not_used
            TriState.ENABLED_IS -> MR.strings.tristate_included
            TriState.ENABLED_NOT -> MR.strings.tristate_excluded
        },
    )
    val interactive = enabled && onStateChange != null
    SettingsRow(
        title = title,
        modifier = modifier.semantics { stateDescription = stateText },
        chosen = state != TriState.DISABLED,
        subtitle = subtitle,
        // An X box rather than Material's dash, so "excluded" does not read as "partly selected".
        leading = {
            Icon(
                imageVector = when (state) {
                    TriState.DISABLED -> MaterialSymbols.Rounded.CheckBoxOutlineBlank
                    TriState.ENABLED_IS -> MaterialSymbols.RoundedFilled.CheckBox
                    TriState.ENABLED_NOT -> MaterialSymbols.RoundedFilled.DisabledByDefault
                },
                contentDescription = null,
                tone = when {
                    !interactive -> ContentTone.Disabled
                    state == TriState.DISABLED -> ContentTone.Secondary
                    else -> ContentTone.Primary
                },
            )
        },
        enabled = interactive,
        role = Role.Checkbox,
        onClick = {
            onStateChange?.invoke(
                when (state) {
                    TriState.DISABLED -> TriState.ENABLED_IS
                    TriState.ENABLED_IS -> TriState.ENABLED_NOT
                    TriState.ENABLED_NOT -> TriState.DISABLED
                },
            )
        },
    )
}
