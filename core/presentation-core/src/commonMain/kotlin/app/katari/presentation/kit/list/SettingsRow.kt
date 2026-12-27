package app.katari.presentation.kit.list

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.offset
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.automirroredrounded.KeyboardArrowRight
import app.katari.icons.materialsymbols.rounded.KeyboardArrowDown
import app.katari.icons.materialsymbols.rounded.KeyboardArrowUp
import app.katari.presentation.kit.content.Icon
import app.katari.presentation.kit.content.LocalTabularFigures
import app.katari.presentation.kit.content.LogoSize
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.content.TonedSpan
import app.katari.presentation.kit.content.TonedText
import app.katari.presentation.kit.content.progressReading
import app.katari.presentation.kit.content.tonedString
import app.katari.presentation.kit.pointer.clickTarget
import app.katari.presentation.kit.surface.OnSelectionFill
import app.katari.presentation.kit.surface.SurfaceContainer
import app.katari.presentation.kit.surface.background
import app.katari.presentation.kit.surface.colors
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.DimmedContent
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import app.katari.presentation.kit.theme.UndimmedContent
import tachiyomi.core.common.preference.Preference
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * The base of every row: optional [icon] or [leading] control, a title with an optional subtitle, and an optional
 * [trailing] control or controls. Where a row made for the job fits, such as a [ToggleRow], [ChoiceRow] or [SelectRow],
 * use that instead. A row that opens a page of its own with [onClick], such as one of Settings' sections or a backup
 * destination's backups, sets [opensPage]: an arrow after its controls says so. So does a row on a page of content that
 * leads on to more of it, such as a series' related entries. A row that acts where it is, or opens a dialog, a picker or
 * something outside the app, takes none.
 *
 * [subtitleTone] marks a subtitle that reports a state by its colour role, such as a warning. [iconAlert] marks the
 * icon instead, for a row that tells of a problem while its subtitle explains it calmly. [subtitleState] follows the
 * subtitle with a short state in its own tone, marked by a dot, such as Live after the account on Sync's status.
 * [showsProgress] marks a row whose texts follow work under way, such as Sync's status with a sync's percent: they show
 * every change in figures of one width, while accessibility services read them as they were moments ago
 * ([progressReading]).
 *
 * [setting] is the setting the row edits, whose mark the app shows after the title ([SettingMarks]).
 *
 * A [nested] row belongs to the logo-led row above it, such as a source's feeds under the source: it starts where that
 * row's text does.
 *
 * [expanded] marks a row that opens rows under it in its card, such as the changes behind a setting another device
 * changed, with an arrow after its controls that says whether they are open; [onClick] opens and closes them.
 *
 * [below] sits under the title and subtitle, as wide as they are; [belowUnderTrailing] runs it on under the controls to
 * the row's end, such as a bar that rows with and without an arrow line up by.
 *
 * [chosen] fills the row in a dialog, for the option picked there. A row that isn't [enabled] is dimmed but for its
 * [subtitle], which says why.
 */
@Composable
fun SettingsRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    icon: ImageVector? = null,
    iconAlert: Boolean = false,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    titleSuffix: (@Composable () -> Unit)? = null,
    setting: Preference<*>? = null,
    subtitleMaxLines: Int = Int.MAX_VALUE,
    subtitleTone: ContentTone = ContentTone.Inherit,
    subtitleState: TonedSpan? = null,
    showsProgress: Boolean = false,
    enabled: Boolean = true,
    role: Role? = null,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    below: (@Composable () -> Unit)? = null,
    nested: Boolean = false,
    expanded: Boolean? = null,
    opensPage: Boolean = false,
    belowUnderTrailing: Boolean = false,
    chosen: Boolean = false,
) {
    val mark = rememberRowSettingMark(setting, title, LocalRowDensity.current.titleRole, titleSuffix)
    RowFrame(
        modifier = modifier.then(mark.rowModifier),
        indent = if (nested) LogoSize.Row.side(KatariTheme.sizes) + KatariTheme.spacing.l else KatariTheme.sizes.none,
        chosen = chosen,
        enabled = enabled,
        role = role,
        onClick = onClick,
        onLongClick = onLongClick,
    ) {
        TrailingControlsLayout(
            leading = {
                when {
                    leading != null -> leading()
                    icon != null && LocalInRowGroup.current -> RowIconTile(icon, iconAlert)
                    icon != null -> Icon(
                        icon,
                        contentDescription = null,
                        tone = if (iconAlert) ContentTone.Error else ContentTone.Secondary,
                    )
                }
            },
            words = {
                CompositionLocalProvider(LocalTabularFigures provides showsProgress) {
                    RowTitle(title, mark.titleSuffix, if (showsProgress) readAs(progressReading(title)) else Modifier)
                    UndimmedContent {
                        RowSubtitle(subtitle, subtitleTone, subtitleState, subtitleMaxLines, showsProgress)
                    }
                }
            },
            trailing = {
                if (trailing != null || expanded != null || opensPage || mark.reset != null) {
                    RowTrailing {
                        mark.reset?.invoke()
                        trailing?.invoke()
                        if (expanded != null) {
                            Icon(
                                imageVector = if (expanded) {
                                    MaterialSymbols.Rounded.KeyboardArrowUp
                                } else {
                                    MaterialSymbols.Rounded.KeyboardArrowDown
                                },
                                contentDescription = null,
                                tone = ContentTone.Secondary,
                            )
                        }
                        if (opensPage) {
                            Icon(
                                imageVector = MaterialSymbols.AutoMirroredRounded.KeyboardArrowRight,
                                contentDescription = null,
                                tone = ContentTone.Secondary,
                            )
                        }
                    }
                }
            },
            leadingGap = KatariTheme.spacing.l,
            trailingGap = KatariTheme.spacing.l,
            below = { below?.invoke() },
            belowUnderTrailing = belowUnderTrailing,
        )
    }
}

@Composable
private fun RowSubtitle(
    subtitle: String?,
    tone: ContentTone,
    state: TonedSpan?,
    maxLines: Int,
    showsProgress: Boolean,
) {
    if (state != null) {
        val spans = listOfNotNull(
            subtitle?.takeIf { it.isNotBlank() }?.let { TonedSpan(it, tone) },
            state.copy(text = "\u25CF\u00A0${state.text}", keepWhole = true),
        )
        TonedText(
            spans = spans,
            modifier = if (showsProgress) {
                readAs(progressReading(tonedString(spans, SUBTITLE_STATE_SEPARATOR).text))
            } else {
                Modifier
            },
            role = TextRole.Supporting,
            separator = SUBTITLE_STATE_SEPARATOR,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis,
        )
    } else if (!subtitle.isNullOrBlank()) {
        Text(
            subtitle,
            modifier = if (showsProgress) readAs(progressReading(subtitle)) else Modifier,
            role = TextRole.Supporting,
            tone = tone,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * The controls at a row's end, such as an indicator before a switch, set apart by one gap so no caller lays them out
 * on its own.
 */
@Composable
internal fun RowTrailing(content: @Composable () -> Unit) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(KatariTheme.spacing.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        content()
    }
}

@Composable
internal fun RowFrame(
    modifier: Modifier,
    indent: Dp = KatariTheme.sizes.none,
    chosen: Boolean = false,
    enabled: Boolean,
    role: Role?,
    onClick: (() -> Unit)?,
    onLongClick: (() -> Unit)?,
    content: @Composable () -> Unit,
) {
    val density = LocalRowDensity.current
    val clickable = onClick != null || onLongClick != null
    val inDialog = LocalInDialog.current
    // Outside a dialog the row group or the row's control shows what is chosen
    val filled = chosen && inDialog
    val cell = LocalRowCell.current
    // A dialog's rows reach into its margin with rounded corners, except in a card of several columns, whose lines
    // bound the cell
    val reachesIntoMargin = inDialog && cell == null
    val bleed = if (reachesIntoMargin) KatariTheme.spacing.m else KatariTheme.sizes.none
    Box(
        modifier = Modifier
            .then(
                if (reachesIntoMargin) {
                    Modifier
                        .padding(vertical = KatariTheme.spacing.xxs / 2)
                        .bleed(bleed)
                        .clip(KatariTheme.shapes.medium)
                } else {
                    Modifier
                },
            )
            .then(
                when {
                    !filled -> Modifier
                    cell == null -> Modifier.background(SurfaceContainer.Selected)
                    else -> Modifier.fillRowCell(cell, SurfaceContainer.Selected.colors(KatariTheme.colors).first)
                },
            )
            .then(modifier)
            .then(
                if (clickable) {
                    Modifier.clickTarget(enabled).combinedClickable(
                        enabled = enabled,
                        role = role,
                        onLongClick = onLongClick,
                        onClick = { onClick?.invoke() },
                    )
                } else {
                    Modifier.focusableToReorder()
                },
            )
            .fillMaxWidth()
            .padding(horizontal = LocalRowInset.current + bleed, vertical = density.verticalPadding)
            .padding(start = indent),
    ) {
        OnSelectionFill(filled) { DimmedContent(dimmed = !enabled, content) }
    }
}

/**
 * A row's title and what follows it, such as a profile chip or a sync mark: after the title's last word when it fits
 * there, otherwise on the next line, so a title that wraps doesn't leave it on a line of its own.
 */
@Composable
internal fun RowTitle(
    title: String,
    suffix: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier,
    role: TextRole = LocalRowDensity.current.titleRole,
    tone: ContentTone = ContentTone.Inherit,
) {
    if (suffix == null) {
        Text(title, modifier = modifier, role = role, tone = tone, wholeWords = true)
        return
    }
    val gap = KatariTheme.spacing.s
    val lineGap = KatariTheme.spacing.xs
    val titleLayout = remember { TitleLayout() }
    Layout(
        content = {
            Text(
                title,
                modifier = modifier,
                role = role,
                tone = tone,
                wholeWords = true,
                onTextLayout = { titleLayout.result = it },
            )
            Row(horizontalArrangement = Arrangement.spacedBy(gap), verticalAlignment = Alignment.CenterVertically) {
                suffix()
            }
        },
    ) { measurables, constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val text = measurables[0].measure(loose)
        val trailing = measurables[1].measure(loose)
        val lines = titleLayout.result
        val last = (lines?.lineCount ?: 1) - 1
        // How far the last line reaches from the start edge, which is the right one in a right-to-left layout
        val lineEnd = when {
            lines == null -> text.width
            layoutDirection == LayoutDirection.Ltr -> lines.getLineRight(last).roundToInt()
            else -> text.width - lines.getLineLeft(last).roundToInt()
        }
        val afterTitle = lineEnd + gap.roundToPx()
        // A suffix may draw nothing, such as a sync mark on a device that isn't linked
        if (trailing.width == 0) {
            layout(text.width, text.height) { text.placeRelative(0, 0) }
        } else if (afterTitle + trailing.width <= constraints.maxWidth) {
            val lineMiddle = lines?.let { (it.getLineTop(last) + it.getLineBottom(last)) / 2 } ?: (text.height / 2f)
            val trailingTop = (lineMiddle - trailing.height / 2f).roundToInt()
            val shift = (-trailingTop).coerceAtLeast(0)
            layout(
                width = max(text.width, afterTitle + trailing.width),
                height = max(text.height + shift, trailingTop + shift + trailing.height),
            ) {
                text.placeRelative(0, shift)
                trailing.placeRelative(afterTitle, trailingTop + shift)
            }
        } else {
            val trailingTop = text.height + lineGap.roundToPx()
            layout(width = max(text.width, trailing.width), height = trailingTop + trailing.height) {
                text.placeRelative(0, 0)
                trailing.placeRelative(0, trailingTop)
            }
        }
    }
}

/** The title's lines as last laid out, read by [RowTitle] to place what follows the last one. */
private class TitleLayout {
    var result: TextLayoutResult? = null
}

// Widens the element by [horizontal] on each side without taking more room in its parent.
internal fun Modifier.bleed(horizontal: Dp): Modifier = layout { measurable, constraints ->
    val extra = horizontal.roundToPx() * 2
    val placeable = measurable.measure(constraints.offset(horizontal = extra))
    layout((placeable.width - extra).coerceAtLeast(0), placeable.height) {
        placeable.place(-extra / 2, 0)
    }
}

// The state's dot sets it apart; a separator as well would be left at the end of the line where the state wraps
private const val SUBTITLE_STATE_SEPARATOR = " "

/** Has accessibility services read [text] in place of what the text shows. */
private fun readAs(text: String): Modifier = Modifier.clearAndSetSemantics { this.text = AnnotatedString(text) }
