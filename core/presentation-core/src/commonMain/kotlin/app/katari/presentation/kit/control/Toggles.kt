package app.katari.presentation.kit.control

import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.state.ToggleableState
import app.katari.presentation.kit.focus.controlPlace
import app.katari.presentation.kit.focus.rememberControlInteractions
import app.katari.presentation.kit.theme.KatariTheme

/**
 * A standalone switch. Settings use the kit's toggle row, which picks between a switch and a checkbox. Disabled and on,
 * it keeps a dimmed accent track, where Material's default reads as off in a dark scheme.
 */
@Composable
fun Switch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val colors = KatariTheme.colors
    androidx.compose.material3.Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier = modifier.controlPlace(enabled && onCheckedChange != null),
        enabled = enabled,
        interactionSource = rememberControlInteractions(),
        colors = SwitchDefaults.colors(
            disabledCheckedTrackColor = colors.disabledSelectedContainer,
            disabledCheckedThumbColor = colors.onPrimary,
        ),
    )
}

/** A bare checkbox, for where no row brings one. An item of a set where any number can be picked is a `CheckRow`. */
@Composable
fun Checkbox(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    androidx.compose.material3.Checkbox(
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier = modifier.controlPlace(enabled && onCheckedChange != null),
        enabled = enabled,
        interactionSource = rememberControlInteractions(),
    )
}

/**
 * A bare checkbox with a third state, for where no row brings one. A filter that includes, excludes or ignores is a
 * `TriStateRow`.
 */
@Composable
fun TriStateCheckbox(
    state: ToggleableState,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    androidx.compose.material3.TriStateCheckbox(
        state,
        onClick,
        modifier.controlPlace(enabled && onClick != null),
        enabled,
        interactionSource = rememberControlInteractions(),
    )
}

/**
 * A bare radio button, for where no row brings one. An option of a set where only one can be chosen is a `ChoiceRow`.
 */
@Composable
fun RadioButton(
    selected: Boolean,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    androidx.compose.material3.RadioButton(
        selected,
        onClick,
        modifier.controlPlace(enabled && onClick != null),
        enabled,
        interactionSource = rememberControlInteractions(),
    )
}
