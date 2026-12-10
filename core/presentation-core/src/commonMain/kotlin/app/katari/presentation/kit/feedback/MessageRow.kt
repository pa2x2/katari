package app.katari.presentation.kit.feedback

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import app.katari.presentation.kit.content.ProvideTextRole
import app.katari.presentation.kit.list.TrailingControlsLayout
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole

/**
 * A message with the controls that act on it, inside an overlay pill or panel or among a list's rows, such as a
 * reader's text tools saying what they wait for, a page translation problem with its fix, a player's notice with its
 * actions or a feed's failed load with Retry. [leading], such as a wait indicator or an icon, comes before the
 * [message], in body text unless it sets a role, and the [controls] end the row. The controls stay beside the message
 * while it keeps a readable line; where they would squeeze it, the message takes the width and the controls go under
 * it, at the end. Controls never shrink either: those that don't fit on one line continue on the next, so group the
 * ones that belong together, such as a set of tool buttons, in a row of their own. Without a message the controls are
 * the row's content and start at its start. The row is as wide as what it holds; fill the width with the modifier to
 * keep the controls at the end of what holds it.
 */
@Composable
fun MessageRow(
    message: (@Composable () -> Unit)?,
    modifier: Modifier = Modifier,
    leading: @Composable () -> Unit = {},
    controls: (@Composable RowScope.() -> Unit)? = null,
) {
    val spacing = KatariTheme.spacing
    TrailingControlsLayout(
        leading = leading,
        words = { if (message != null) ProvideTextRole(TextRole.Body, message) },
        trailing = {
            if (controls != null) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(
                        spacing.s,
                        if (message != null) Alignment.End else Alignment.Start,
                    ),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    controls()
                }
            }
        },
        leadingGap = spacing.m,
        trailingGap = spacing.s,
        fillsWidth = false,
        // Beside controls as tall as a touch target, the text keeps a margin of its own once it wraps; under it, the
        // controls' touch padding is gap enough
        textMargin = if (controls != null) spacing.s else KatariTheme.sizes.none,
        stackedGap = KatariTheme.sizes.none,
        textEndInset = if (controls != null) spacing.l - spacing.xs else KatariTheme.sizes.none,
        modifier = modifier.padding(
            start = spacing.l,
            end = if (controls != null) spacing.xs else spacing.l,
            top = if (controls != null) KatariTheme.sizes.none else spacing.s,
            bottom = if (controls != null) KatariTheme.sizes.none else spacing.s,
        ),
    )
}
