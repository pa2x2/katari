package app.katari.presentation.kit.list

import androidx.annotation.ColorInt
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import app.katari.presentation.kit.focus.framedRipple
import app.katari.presentation.kit.pointer.clickTarget
import app.katari.presentation.kit.pointer.touchMargin
import app.katari.presentation.kit.theme.KatariTheme

/**
 * A titled set of colour swatches where one can be chosen, such as the colour of subtitle text. The [colors] are
 * values the setting offers, stored as ARGB integers, so they stay the same in every theme.
 */
@Composable
fun ColorChoiceRow(
    title: String,
    colors: List<Int>,
    @ColorInt selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        SectionHeader(title)
        ColorSwatches(
            colors = colors,
            selected = selected,
            onSelect = onSelect,
            modifier = Modifier.padding(
                start = LocalRowInset.current,
                end = LocalRowInset.current,
                bottom = LocalRowDensity.current.verticalPadding,
            ),
        )
    }
}

/** Colour swatches where one can be chosen, without a title, such as under tabs that already name the colour. */
@Composable
fun ColorSwatches(
    colors: List<Int>,
    @ColorInt selected: Int?,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(KatariTheme.spacing.s),
        verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.l),
    ) {
        colors.forEach { color ->
            ColorSwatch(color = color, selected = color == selected, onClick = { onSelect(color) })
        }
    }
}

@Composable
private fun ColorSwatch(
    @ColorInt color: Int,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val shape = KatariTheme.shapes.medium
    val sizes = KatariTheme.sizes
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            // Up to halfway to the swatches around it
            .touchMargin(KatariTheme.spacing.xs, KatariTheme.spacing.s)
            .clickTarget()
            .selectable(
                selected = selected,
                interactionSource = interactionSource,
                indication = null,
                role = Role.RadioButton,
                onClick = onClick,
            )
            .padding(horizontal = KatariTheme.spacing.xs, vertical = KatariTheme.spacing.s)
            .size(sizes.iconLarge)
            .clip(shape)
            .background(Color(color))
            .border(
                width = if (selected) sizes.selectedBorder else sizes.border,
                color = if (selected) KatariTheme.colors.primary else KatariTheme.colors.outlineVariant,
                shape = shape,
            )
            .indication(interactionSource, framedRipple(focusRingShape = shape)),
    )
}
