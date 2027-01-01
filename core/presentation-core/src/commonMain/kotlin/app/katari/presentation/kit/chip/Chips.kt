package app.katari.presentation.kit.chip

import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.InputChip
import androidx.compose.material3.InputChipDefaults
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Check
import app.katari.icons.materialsymbols.rounded.Close
import app.katari.icons.materialsymbols.rounded.Remove
import app.katari.presentation.kit.content.Badge
import app.katari.presentation.kit.content.BadgeTone
import app.katari.presentation.kit.content.Icon
import app.katari.presentation.kit.content.ProvideTextRole
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.content.inDirectionOf
import app.katari.presentation.kit.focus.controlPlace
import app.katari.presentation.kit.focus.framedRipple
import app.katari.presentation.kit.focus.rememberControlInteractions
import app.katari.presentation.kit.pointer.clickTarget
import app.katari.presentation.kit.pointer.touchMargin
import app.katari.presentation.kit.selection.secondaryClickAsLongClick
import app.katari.presentation.kit.surface.OnContainerFill
import app.katari.presentation.kit.surface.Surface
import app.katari.presentation.kit.surface.SurfaceContainer
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.LocalContentColor
import app.katari.presentation.kit.theme.TextRole
import app.katari.presentation.kit.theme.color
import tachiyomi.core.common.preference.TriState
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * A chip that switches a filter or option on and off; shows a check while [selected] unless it has an [icon]. Picking it
 * never changes its width, so the chips after it stay where they are.
 * [tag] marks the option with a short word after the label, such as the player a track plays only in.
 * [count] adds a small badge after the label, such as how many filters the chip's sheet has changed; the badge is
 * hidden from accessibility services, so describe it through the chip's state description.
 */
@Composable
fun FilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    tag: String? = null,
    count: Int? = null,
) {
    androidx.compose.material3.FilterChip(
        selected = selected,
        onClick = onClick,
        label = {
            OnContainerFill(if (selected) SurfaceContainer.Selected else SurfaceContainer.None) {
                SideMark(MaterialSymbols.Rounded.Check.takeIf { selected && icon == null }) {
                    FilterChipLabel(label, tag, count)
                }
            }
        },
        modifier = modifier.controlPlace(enabled),
        enabled = enabled,
        interactionSource = rememberControlInteractions(),
        leadingIcon = icon?.let { { Icon(it, null, Modifier.size(FilterChipDefaults.IconSize)) } },
    )
}

@Composable
private fun FilterChipLabel(label: String, tag: String?, count: Int?) {
    if (tag == null && count == null) {
        ChipLabel(label)
        return
    }
    Row(
        horizontalArrangement = Arrangement.spacedBy(KatariTheme.spacing.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ChipLabel(label)
        tag?.let { Badge(text = it, tone = BadgeTone.Muted) }
        count?.let {
            Badge(
                text = it.toString(),
                modifier = Modifier.clearAndSetSemantics {},
                tone = BadgeTone.Primary,
            )
        }
    }
}

/**
 * A chip that starts an action, such as opening a picker. [onClickLabel] tells accessibility services what the tap
 * does when the label alone does not, such as a language chip that changes the language.
 */
@Composable
fun AssistChip(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    trailingIcon: ImageVector? = null,
    enabled: Boolean = true,
    onClickLabel: String? = null,
) {
    AssistChip(
        onClick = onClick,
        modifier = modifier,
        icon = icon,
        trailingIcon = trailingIcon,
        enabled = enabled,
        onClickLabel = onClickLabel,
    ) {
        ChipLabel(label)
    }
}

/**
 * An [AssistChip] whose label is more than plain text, such as a language pair drawn with arrow icons. Text in [label]
 * takes the chip's style when it sets no role, and should keep to one line.
 */
@Composable
fun AssistChip(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    trailingIcon: ImageVector? = null,
    enabled: Boolean = true,
    onClickLabel: String? = null,
    label: @Composable () -> Unit,
) {
    androidx.compose.material3.AssistChip(
        onClick = onClick,
        label = label,
        // Outer semantics apply after the chip's own click semantics, so this replaces its unlabelled action.
        modifier = if (onClickLabel != null && enabled) {
            modifier.semantics {
                this.onClick(label = onClickLabel) {
                    onClick()
                    true
                }
            }
        } else {
            modifier
        }.controlPlace(enabled),
        enabled = enabled,
        interactionSource = rememberControlInteractions(),
        leadingIcon = icon?.let { { Icon(it, null, Modifier.size(KatariTheme.sizes.iconSmall)) } },
        trailingIcon = trailingIcon?.let { { Icon(it, null, Modifier.size(KatariTheme.sizes.iconSmall)) } },
    )
}

/**
 * A chip for a value the user entered or picked; [onRemove] adds a remove button beside the label. [excluded] marks a
 * value that is filtered out rather than in: it is struck through on the error container so it never reads as picked.
 */
@Composable
fun InputChip(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    icon: ImageVector? = null,
    onRemove: (() -> Unit)? = null,
    enabled: Boolean = true,
    excluded: Boolean = false,
) {
    val colors = KatariTheme.colors
    InputChip(
        selected = selected,
        onClick = onClick,
        label = { ChipLabel(label, struckThrough = excluded) },
        modifier = modifier.controlPlace(enabled),
        enabled = enabled,
        interactionSource = rememberControlInteractions(),
        leadingIcon = icon?.let { { Icon(it, null, Modifier.size(KatariTheme.sizes.iconSmall)) } },
        trailingIcon = onRemove?.let {
            {
                Icon(
                    MaterialSymbols.Rounded.Close,
                    contentDescription = stringResource(MR.strings.action_remove),
                    modifier = Modifier
                        .touchMargin(RemoveSideMargin, RemoveEndMargin)
                        .clickTarget(enabled)
                        .clickable(
                            interactionSource = null,
                            indication = framedRipple(bounded = false, radius = InputChipDefaults.Height / 2),
                            enabled = enabled,
                            role = Role.Button,
                            onClick = it,
                        )
                        .padding(horizontal = RemoveSideMargin, vertical = RemoveEndMargin)
                        .size(KatariTheme.sizes.iconSmall),
                )
            }
        },
        colors = if (excluded) {
            InputChipDefaults.inputChipColors(
                containerColor = colors.errorContainer,
                labelColor = colors.onErrorContainer,
                leadingIconColor = colors.onErrorContainer,
                trailingIconColor = colors.onErrorContainer,
                selectedContainerColor = colors.errorContainer,
                selectedLabelColor = colors.onErrorContainer,
                selectedLeadingIconColor = colors.onErrorContainer,
                selectedTrailingIconColor = colors.onErrorContainer,
            )
        } else {
            InputChipDefaults.inputChipColors()
        },
    )
}

/**
 * A filter chip that can include, exclude or ignore what it names. Tapping runs [onClick], which normally moves to the
 * next state; [onLongClick], which a right-click runs too, is a shortcut such as excluding directly, announced as
 * [onLongClickLabel]. Excluded chips are struck through on the error container so they never read as included. Its
 * width is the same in every state, as a [FilterChip]'s is.
 */
@Composable
fun TriStateChip(
    label: String,
    state: TriState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    onLongClickLabel: String? = null,
) {
    val stateText = stringResource(
        when (state) {
            TriState.DISABLED -> MR.strings.tristate_not_used
            TriState.ENABLED_IS -> MR.strings.tristate_included
            TriState.ENABLED_NOT -> MR.strings.tristate_excluded
        },
    )
    val (container, content) = when (state) {
        TriState.DISABLED -> SurfaceContainer.None to ContentTone.Secondary
        TriState.ENABLED_IS -> SurfaceContainer.SecondaryContainer to ContentTone.Inherit
        TriState.ENABLED_NOT -> SurfaceContainer.ErrorContainer to ContentTone.Inherit
    }
    Surface(
        modifier = modifier.minimumInteractiveComponentSize(),
        container = container,
        shape = FilterChipDefaults.shape,
        outlined = state == TriState.DISABLED,
    ) {
        Row(
            modifier = Modifier
                .secondaryClickAsLongClick(onLongClick)
                .clickTarget()
                .combinedClickable(
                    role = Role.Checkbox,
                    onLongClickLabel = onLongClickLabel,
                    onLongClick = onLongClick,
                    onClick = onClick,
                )
                .semantics {
                    stateDescription = stateText
                    toggleableState = when (state) {
                        TriState.DISABLED -> ToggleableState.Off
                        TriState.ENABLED_IS -> ToggleableState.On
                        TriState.ENABLED_NOT -> ToggleableState.Indeterminate
                    }
                }
                .heightIn(min = FilterChipDefaults.Height)
                .padding(horizontal = ChipSidePadding),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val mark = when (state) {
                TriState.DISABLED -> null
                TriState.ENABLED_IS -> MaterialSymbols.Rounded.Check
                TriState.ENABLED_NOT -> MaterialSymbols.Rounded.Remove
            }
            ProvideTextRole(TextRole.Label) {
                SideMark(mark) {
                    ChipLabel(label, struckThrough = state == TriState.ENABLED_NOT, tone = content)
                }
            }
        }
    }
}

/** A chip offering a suggested value. */
@Composable
fun SuggestionChip(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
) {
    SuggestionChip(
        onClick = onClick,
        label = { ChipLabel(label) },
        modifier = modifier.controlPlace(enabled),
        enabled = enabled,
        interactionSource = rememberControlInteractions(),
        icon = icon?.let { { Icon(it, null, Modifier.size(KatariTheme.sizes.iconSmall)) } },
    )
}

/**
 * Draws [mark] before a chip's [label] in the padding the chip keeps at its sides, moving the label over by as much as
 * the mark needs, so a chip with a mark is as wide as one without.
 */
@Composable
private fun SideMark(mark: ImageVector?, label: @Composable () -> Unit) {
    Layout(
        content = {
            Box { label() }
            if (mark != null) Icon(mark, null, Modifier.size(SideMarkSize))
        },
    ) { measurables, constraints ->
        val text = measurables[0].measure(constraints)
        val drawn = measurables.getOrNull(1)?.measure(Constraints())
        layout(text.width, text.height) {
            if (drawn == null) {
                text.placeRelative(0, 0)
            } else {
                val start = (SideMarkInset - ChipSidePadding).roundToPx()
                drawn.placeRelative(start, (text.height - drawn.height) / 2)
                text.placeRelative(start + drawn.width + SideMarkGap.roundToPx(), 0)
            }
        }
    }
}

// Chip labels stay on one line and shorten when the chip is squeezed.
@Composable
private fun ChipLabel(label: String, struckThrough: Boolean = false, tone: ContentTone = ContentTone.Inherit) {
    if (struckThrough) {
        androidx.compose.material3.Text(
            text = label,
            color = tone.color(fallback = LocalContentColor.current),
            textDecoration = TextDecoration.LineThrough,
            style = LocalTextStyle.current.inDirectionOf(label),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    } else {
        Text(label, tone = tone, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

// Material's filter chip keeps the same
private val ChipSidePadding = 16.dp

// The mark's icon has blank space of its own around what it draws, so it stands closer to the chip's edge and the label
// than they look apart. Any more here comes off the space after the label, which then looks cut off.
private val SideMarkSize = 16.dp
private val SideMarkGap = 2.dp
private val SideMarkInset = 4.dp

// The × reaches from the label to the chip's end, and a little past the chip's edges, as the chip's own press does
private val RemoveSideMargin = 7.dp
private val RemoveEndMargin = 11.dp
