package app.katari.presentation.kit.list

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.FlowRowScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.clearAndSetSemantics
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.ArrowDownward
import app.katari.icons.materialsymbols.rounded.ArrowUpward
import app.katari.presentation.kit.content.Icon
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.control.Slider
import app.katari.presentation.kit.surface.Pill
import app.katari.presentation.kit.surface.SurfaceContainer
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.DimmedContent
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import tachiyomi.core.common.preference.Preference

/**
 * A setting picked on a slider, with the current value shown as a pill beside the title. [setting] is the setting it
 * picks, whose mark the app shows after the title ([SettingMarks]).
 */
@Composable
fun SliderRow(
    title: String,
    value: Int,
    valueRange: IntProgression,
    onValueChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    valueText: String = value.toString(),
    steps: Int = with(valueRange) { ((last - first) - 1).coerceAtLeast(0) },
    enabled: Boolean = true,
    setting: Preference<*>? = null,
) {
    val haptic = LocalHapticFeedback.current
    val density = LocalRowDensity.current
    val mark = rememberRowSettingMark(setting, title, density.titleRole, suffix = null)
    Column(
        modifier = modifier
            .then(mark.rowModifier)
            .fillMaxWidth()
            .padding(horizontal = LocalRowInset.current, vertical = density.verticalPadding),
        verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.xxs),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(KatariTheme.spacing.s),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                DimmedContent(!enabled) { RowTitle(title, mark.titleSuffix, Modifier.saidBySlider()) }
                if (subtitle != null) Text(subtitle, role = TextRole.Supporting)
            }
            mark.reset?.invoke()
            Pill(
                text = valueText,
                modifier = Modifier.saidBySlider(),
                container = if (enabled) SurfaceContainer.High else SurfaceContainer.Disabled,
            )
        }
        Slider(
            value = value,
            onValueChange = { changed ->
                if (changed != value) {
                    onValueChange(changed)
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
            },
            contentDescription = title,
            valueDescription = valueText,
            enabled = enabled,
            valueRange = valueRange,
            steps = steps,
        )
    }
}

private fun Modifier.saidBySlider() = clearAndSetSemantics {}

/** A sort option; [descending] null means the list is not sorted by it. */
@Composable
fun SortRow(
    title: String,
    descending: Boolean?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    SettingsRow(
        title = title,
        modifier = modifier,
        leading = {
            when (descending) {
                true -> Icon(MaterialSymbols.Rounded.ArrowDownward, null, tone = ContentTone.Primary)
                false -> Icon(MaterialSymbols.Rounded.ArrowUpward, null, tone = ContentTone.Primary)
                null -> androidx.compose.foundation.layout.Spacer(Modifier.size(KatariTheme.sizes.icon))
            }
        },
        onClick = onClick,
    )
}

/** An explanation in a sheet or dialog, such as what a filter covers. Without [showIcon] it reads as a note. */
@Composable
fun InfoRow(
    text: String,
    modifier: Modifier = Modifier,
    showIcon: Boolean = true,
) {
    NoteText(
        text = text,
        showIcon = showIcon,
        tone = ContentTone.Inherit,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = LocalRowInset.current, vertical = KatariTheme.spacing.l),
    )
}

/**
 * A row whose body is laid out by the caller across the row's width, such as a segmented choice, a pair of buttons or a
 * playground, under an optional [title]. It keeps the inset of the rows beside it, inside a row group card or not.
 * [supportingText] says what the current choice does under the body, such as whether a series' new chapters download;
 * [supportingTone] marks it, such as a warning that the choice can't take effect. [setting] is the setting the body
 * picks, whose mark the app shows after the title ([SettingMarks]).
 */
@Composable
fun ControlRow(
    modifier: Modifier = Modifier,
    title: String? = null,
    supportingText: String? = null,
    supportingTone: ContentTone = ContentTone.Secondary,
    setting: Preference<*>? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val mark = rememberRowSettingMark(setting, title.orEmpty(), LocalRowDensity.current.titleRole, suffix = null)
    Column(
        modifier = modifier
            .then(mark.rowModifier)
            .fillMaxWidth()
            .padding(horizontal = LocalRowInset.current, vertical = KatariTheme.spacing.l),
        verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.m),
    ) {
        if (title != null) MarkedTitleLine(title, mark)
        content()
        if (supportingText != null) Text(supportingText, role = TextRole.Supporting, tone = supportingTone)
    }
}

/**
 * A group of chips under a group header, such as quick filters in a sheet. It sits between row group cards, with its
 * chips lined up with their edges. Without a [title] the chips stand on their own, such as a sheet's switch between all
 * its filters and the changed ones under its status line. [supportingText] explains the choice under the chips, such as
 * why one is disabled. [titleSuffix] follows the header, such as the mark of a choice for one title. [setting] is the
 * setting the chips pick, whose mark the app shows after that ([SettingMarks]).
 */
@Composable
fun ChipsRow(
    title: String?,
    modifier: Modifier = Modifier,
    supportingText: String? = null,
    titleSuffix: (@Composable () -> Unit)? = null,
    setting: Preference<*>? = null,
    content: @Composable FlowRowScope.() -> Unit,
) {
    val bottomPadding = LocalRowDensity.current.verticalPadding
    Column(modifier) {
        if (title != null) RowGroupHeader(title, trailing = titleSuffix, setting = setting)
        FlowRow(
            modifier = Modifier.padding(
                start = rowGroupEdgeInset(),
                end = rowGroupEdgeInset(),
                bottom = if (supportingText == null) bottomPadding else KatariTheme.spacing.s,
            ),
            horizontalArrangement = Arrangement.spacedBy(KatariTheme.spacing.s),
            content = content,
        )
        if (supportingText != null) {
            Text(
                text = supportingText,
                role = TextRole.Supporting,
                modifier = Modifier.padding(
                    start = rowGroupTextInset(),
                    end = rowGroupTextInset(),
                    bottom = bottomPadding,
                ),
            )
        }
    }
}
