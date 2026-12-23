package app.katari.presentation.kit.content

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import app.katari.presentation.kit.list.bleed
import app.katari.presentation.kit.menu.ContextMenuBox
import app.katari.presentation.kit.menu.DropdownMenu
import app.katari.presentation.kit.menu.MenuWidth
import app.katari.presentation.kit.pointer.clickCursor
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole

/**
 * Facts read as plain lines, each [Figure.label] at the start and its [Figure.value] at the end, such as the chapter a
 * title was last opened at and the time a session takes on its Activity sheet. A long value wraps at the end rather
 * than pushing its label aside. With a [menu], pressing or right-clicking a line opens it with what can be done with
 * that fact, such as searching for a series' author.
 */
@Composable
fun FactLines(
    facts: List<Figure>,
    modifier: Modifier = Modifier,
    menu: (@Composable ColumnScope.(fact: Figure) -> Unit)? = null,
) {
    val spacing = KatariTheme.spacing
    if (menu == null) {
        Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(spacing.s)) {
            facts.forEach { FactLine(it) }
        }
    } else {
        Column(modifier.fillMaxWidth()) {
            facts.forEach { PressableFactLine(it, menu) }
        }
    }
}

@Composable
private fun PressableFactLine(fact: Figure, menu: @Composable ColumnScope.(fact: Figure) -> Unit) {
    val spacing = KatariTheme.spacing
    var showsMenu by remember { mutableStateOf(false) }
    Box(Modifier.bleed(spacing.s).clip(KatariTheme.shapes.small)) {
        ContextMenuBox(menu = { menu(fact) }) {
            FactLine(
                fact,
                Modifier.clickCursor().clickable { showsMenu = true }.padding(spacing.s),
            )
        }
        // As wide as the menu, which starts where its anchor does, so that it ends under the value
        Box(Modifier.align(Alignment.BottomEnd).width(MenuWidth)) {
            DropdownMenu(expanded = showsMenu, onDismissRequest = { showsMenu = false }) { menu(fact) }
        }
    }
}

@Composable
private fun FactLine(fact: Figure, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(KatariTheme.spacing.l),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = fact.label,
            modifier = Modifier.atMostHalfWide(),
            role = TextRole.Body,
            tone = ContentTone.Secondary,
        )
        Text(
            text = fact.value,
            modifier = Modifier.weight(1f),
            role = TextRole.Body,
            textAlign = TextAlign.End,
            maxLines = MAX_VALUE_LINES,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Keeps a label a source wrote long from taking its value's room. */
private fun Modifier.atMostHalfWide(): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints.copy(minWidth = 0, maxWidth = constraints.maxWidth / 2))
    layout(placeable.width, placeable.height) { placeable.placeRelative(0, 0) }
}

private const val MAX_VALUE_LINES = 4
