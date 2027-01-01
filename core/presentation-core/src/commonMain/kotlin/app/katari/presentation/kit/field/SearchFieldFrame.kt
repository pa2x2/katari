package app.katari.presentation.kit.field

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasurePolicy
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Close
import app.katari.icons.materialsymbols.rounded.Search
import app.katari.presentation.kit.button.IconButton
import app.katari.presentation.kit.content.Icon
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.content.alignedInLayout
import app.katari.presentation.kit.feedback.Tooltip
import app.katari.presentation.kit.shortcut.ShortcutKeys
import app.katari.presentation.kit.shortcut.ShortcutKeysCaps
import app.katari.presentation.kit.surface.SurfaceContainer
import app.katari.presentation.kit.surface.colors
import app.katari.presentation.kit.surface.currentSurfaceContainer
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole

/**
 * The rounded box every search field is drawn in, in a toolbar or above a list: a search icon, the placeholder while
 * [query] is empty, and a clear button labelled [clearLabel] once it isn't. [counter], such as "1 of 2", sits before
 * the clear button. A [focused] field is outlined in the accent, so an empty field being typed in reads apart from one
 * waiting to be. [shortcut] shows at the end of an empty field as the keys that focus it, where the whole placeholder
 * still fits beside them.
 */
@Composable
internal fun SearchFieldFrame(
    query: String,
    placeholder: String,
    clearLabel: String,
    onClear: () -> Unit,
    focused: Boolean,
    modifier: Modifier = Modifier,
    counter: String? = null,
    shortcut: ShortcutKeys? = null,
    innerTextField: @Composable () -> Unit,
) {
    // The field stands a step out from what it sits on; on a sheet, itself filled High, a High field would vanish
    val fill = if (currentSurfaceContainer() ==
        SurfaceContainer.High
    ) {
        SurfaceContainer.Highest
    } else {
        SurfaceContainer.High
    }
    val shape = KatariTheme.shapes.full
    Row(
        modifier = modifier
            .heightIn(min = SearchFieldHeight)
            .background(fill.colors(KatariTheme.colors).first, shape)
            .then(
                if (focused) {
                    Modifier.border(KatariTheme.sizes.selectedBorder, KatariTheme.colors.primary, shape)
                } else {
                    Modifier
                },
            )
            .padding(
                start = KatariTheme.spacing.l,
                // The clear button brings room of its own; text would run into the round end without this
                end = if (query.isEmpty()) KatariTheme.spacing.m else KatariTheme.spacing.xs,
            ),
        horizontalArrangement = Arrangement.spacedBy(KatariTheme.spacing.m),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(MaterialSymbols.Rounded.Search, contentDescription = null, tone = ContentTone.Secondary)
        val gap = KatariTheme.spacing.m
        Layout(
            content = {
                Box {
                    if (query.isEmpty()) {
                        BasicText(
                            text = placeholder,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = searchFieldTextStyle().copy(color = KatariTheme.colors.onSurfaceVariant),
                        )
                    }
                    innerTextField()
                }
                if (shortcut != null && query.isEmpty()) {
                    // With the field's own padding, the room the search icon has at the start
                    Box(Modifier.padding(end = KatariTheme.spacing.l - KatariTheme.spacing.m)) {
                        ShortcutKeysCaps(shortcut)
                    }
                }
            },
            modifier = Modifier.weight(1f),
            measurePolicy = remember(gap) { TextBesideKeys(gap) },
        )
        if (counter != null) {
            Text(counter, role = TextRole.Supporting, tone = ContentTone.Secondary, maxLines = 1)
        }
        if (query.isNotEmpty()) {
            Tooltip(clearLabel) {
                IconButton(
                    icon = MaterialSymbols.Rounded.Close,
                    contentDescription = clearLabel,
                    onClick = onClear,
                    tone = ContentTone.Secondary,
                )
            }
        }
    }
}

/**
 * Lays out the field's text and, at its end, the keys that focus it, which show only where the whole text fits beside
 * them [gap] apart: cut short, the placeholder would no longer say what the field searches.
 */
private class TextBesideKeys(private val gap: Dp) : MeasurePolicy {
    override fun MeasureScope.measure(measurables: List<Measurable>, constraints: Constraints): MeasureResult {
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val keys = measurables.getOrNull(1)?.measure(loose)
        val text = measurables[0]
        val keysRoom = keys?.let { it.width + gap.roundToPx() } ?: 0
        val showsKeys = keys != null && text.maxIntrinsicWidth(constraints.maxHeight) + keysRoom <= constraints.maxWidth
        val width = constraints.maxWidth
        val textWidth = width - if (showsKeys) keysRoom else 0
        val textPlaceable = text.measure(loose.copy(minWidth = textWidth, maxWidth = textWidth))
        val height = maxOf(textPlaceable.height, if (showsKeys) keys.height else 0)
            .coerceIn(constraints.minHeight, constraints.maxHeight)
        return layout(width, height) {
            textPlaceable.placeRelative(0, (height - textPlaceable.height) / 2)
            if (showsKeys) keys.placeRelative(width - keys.width, (height - keys.height) / 2)
        }
    }
}

@Composable
internal fun searchFieldTextStyle(): TextStyle =
    MaterialTheme.typography.bodyLarge.copy(color = KatariTheme.colors.onSurface).alignedInLayout()

private val SearchFieldHeight = 48.dp
