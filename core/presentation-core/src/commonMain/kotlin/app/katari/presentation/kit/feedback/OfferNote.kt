package app.katari.presentation.kit.feedback

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Close
import app.katari.presentation.kit.button.Button
import app.katari.presentation.kit.button.ButtonSize
import app.katari.presentation.kit.button.ButtonStyle
import app.katari.presentation.kit.button.IconButton
import app.katari.presentation.kit.content.Icon
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.focus.takesOffer
import app.katari.presentation.kit.list.TrailingControlsLayout
import app.katari.presentation.kit.surface.Surface
import app.katari.presentation.kit.surface.SurfaceContainer
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * An offer floating over what is being read or watched, such as going to where another device got to: [heading] says
 * what is offered, such as "Desktop is further", and [text] the details, such as the episode and page. Unlike a message
 * it doesn't time out: it stays until [onAction] or [onDismiss], or until what it offers stops applying, which its owner
 * decides, such as when a page is turned. Enter takes it. [icon] names what it is about.
 */
@Composable
fun OfferNote(
    heading: String,
    text: String,
    actionLabel: String,
    onAction: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
) {
    val spacing = KatariTheme.spacing
    Surface(
        modifier = modifier.widthIn(max = OfferMaxWidth),
        container = SurfaceContainer.SecondaryContainer,
        shape = KatariTheme.shapes.medium,
        shadow = true,
    ) {
        TrailingControlsLayout(
            leading = {
                icon?.let { Icon(it, contentDescription = null, modifier = Modifier.size(KatariTheme.sizes.iconSmall)) }
            },
            words = {
                Column {
                    Text(text = heading, role = TextRole.ItemTitle)
                    Text(text = text, role = TextRole.Supporting)
                }
            },
            trailing = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Button(
                        label = actionLabel,
                        onClick = onAction,
                        modifier = Modifier.takesOffer(actionLabel, onAction),
                        style = ButtonStyle.Text,
                        size = ButtonSize.Small,
                    )
                    IconButton(
                        icon = MaterialSymbols.Rounded.Close,
                        contentDescription = stringResource(MR.strings.action_close),
                        onClick = onDismiss,
                    )
                }
            },
            leadingGap = spacing.m,
            trailingGap = spacing.s,
            // The buttons sit an inset off the note's edges, and the text a margin further, where it sits beside them
            // or above them; under it, their touch padding is gap enough
            textMargin = spacing.m - spacing.xs,
            stackedGap = KatariTheme.sizes.none,
            textEndInset = spacing.l - spacing.xs,
            keepsReadableLine = true,
            modifier = Modifier.padding(start = spacing.l, end = spacing.xs, top = spacing.xs, bottom = spacing.xs),
        )
    }
}

// As wide as a snackbar grows, so on a tablet the offer stays a note rather than spanning the page
private val OfferMaxWidth = 560.dp
