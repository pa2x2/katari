package app.katari.presentation.kit.button

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Constraints
import app.katari.presentation.kit.content.NotificationBadge
import app.katari.presentation.kit.content.placeBadge
import app.katari.presentation.kit.theme.KatariTheme

/** A mark pinned to an icon button for what waits behind it. */
sealed interface ButtonBadge {
    /** How many wait, such as filters turned on or changes not sent yet; none shows while it is 0. */
    data class Count(val count: Int) : ButtonBadge

    /**
     * A dot for something new to look at, such as settings another device changed here; [description] names it to
     * accessibility services, which can't see the dot.
     */
    data class New(val description: String) : ButtonBadge
}

/** Reads [badge] as the state of the button it marks, whose [BadgedButton] draws the mark outside the button. */
internal fun Modifier.badgeSemantics(badge: ButtonBadge): Modifier = when (badge) {
    is ButtonBadge.Count -> if (badge.count > 0) {
        semantics { stateDescription = badge.count.toString() }
    } else {
        this
    }
    is ButtonBadge.New -> semantics { stateDescription = badge.description }
}

/**
 * Pins [badge] to the corner of the icon in the middle of [button]. It is drawn over the button rather than in it,
 * whose round shape would cut off a count that hangs over the icon.
 */
@Composable
internal fun BadgedButton(badge: ButtonBadge?, button: @Composable () -> Unit) {
    if (badge == null) {
        button()
        return
    }
    val halfIcon = KatariTheme.sizes.icon / 2
    val mark: @Composable () -> Unit = {
        val hidden = Modifier.clearAndSetSemantics {}
        when (badge) {
            is ButtonBadge.Count -> if (badge.count > 0) NotificationBadge(hidden, count = badge.count)
            is ButtonBadge.New -> NotificationBadge(hidden)
        }
    }
    Layout(contents = listOf(button, mark)) { (buttonSlot, markSlot), constraints ->
        val placeable = buttonSlot.single().measure(constraints)
        val marks = markSlot.map { it.measure(Constraints()) }
        layout(placeable.width, placeable.height) {
            placeable.placeRelative(0, 0)
            marks.forEach {
                placeBadge(
                    badge = it,
                    cornerX = placeable.width / 2 + halfIcon.roundToPx(),
                    cornerY = placeable.height / 2 - halfIcon.roundToPx(),
                )
            }
        }
    }
}
