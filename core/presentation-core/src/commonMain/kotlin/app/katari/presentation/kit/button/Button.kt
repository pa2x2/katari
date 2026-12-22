package app.katari.presentation.kit.button

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.katari.presentation.kit.content.Icon
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.progress.LoadingIndicator
import app.katari.presentation.kit.surface.currentFill
import app.katari.presentation.kit.surface.currentSurfaceContainer
import app.katari.presentation.kit.surface.holdsMediaContent
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariColors
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.readableOn
import tachiyomi.presentation.core.components.material.ButtonColors
import tachiyomi.presentation.core.components.material.Button as ForkedButton
import tachiyomi.presentation.core.components.material.ButtonDefaults as ForkedButtonDefaults

/**
 * Emphasis of a button, from the screen's main action ([Filled]) through the other ways on beside it ([Tonal]) to a
 * low-priority one ([Text]). [Outlined] is for a button that stands for something that can be in effect while it isn't,
 * such as a search that isn't the listing shown; in effect, it is [Tonal].
 */
enum class ButtonStyle { Filled, Tonal, Outlined, Text }

/** [Small] fits a button into a list row, such as the actions of each item in a list. */
enum class ButtonSize { Default, Small }

/**
 * The app's button. [destructive] marks an action that deletes or discards something; a destructive [Filled]
 * button is the confirm style of destructive dialogs. [loading] shows the wait indicator in place of [icon], for an
 * action that is already running. Over video or pages, such as a player notice's action, an [Outlined] or [Text]
 * button takes the media content colour, which reads there in either theme. [labelFromContent] marks a label taken from
 * what the person typed or picked, such as a search query, which can be any length: it keeps to one line and ends with
 * an ellipsis where the button runs out of room.
 */
@Composable
fun Button(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: ButtonStyle = ButtonStyle.Filled,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    destructive: Boolean = false,
    loading: Boolean = false,
    size: ButtonSize = ButtonSize.Default,
    onLongClick: (() -> Unit)? = null,
    labelFromContent: Boolean = false,
) {
    val colors = KatariTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    ForkedButton(
        onClick = onClick,
        // At least the small height rather than exactly it: a large font makes the label taller than that
        modifier = if (size == ButtonSize.Small) modifier.heightIn(min = SmallButtonHeight) else modifier,
        onLongClick = onLongClick,
        enabled = enabled,
        interactionSource = interactionSource,
        elevation = if (style == ButtonStyle.Filled) ForkedButtonDefaults.buttonElevation() else null,
        shape = pressMorphShape(interactionSource),
        border = if (style == ButtonStyle.Outlined) {
            BorderStroke(
                KatariTheme.sizes.border,
                when {
                    !enabled -> colors.disabledContainer
                    destructive -> colors.error
                    else -> colors.outline
                },
            )
        } else {
            null
        },
        colors = buttonColors(style, destructive, currentSurfaceContainer().holdsMediaContent, currentFill(), colors),
        contentPadding = if (size == ButtonSize.Small) {
            SmallButtonPadding
        } else {
            contentPadding(style, icon != null || loading)
        },
    ) {
        if (loading) {
            LoadingIndicator(modifier = Modifier.size(KatariTheme.sizes.iconSmall), tone = ContentTone.Inherit)
            Spacer(Modifier.width(KatariTheme.spacing.s))
        } else if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(KatariTheme.sizes.iconSmall))
            Spacer(Modifier.width(KatariTheme.spacing.s))
        }
        if (labelFromContent) {
            Text(label, modifier = Modifier.weight(1f, fill = false), maxLines = 1, overflow = TextOverflow.Ellipsis)
        } else {
            Text(label, textAlign = TextAlign.Center, wholeWords = true)
        }
    }
}

private fun buttonColors(
    style: ButtonStyle,
    destructive: Boolean,
    onMedia: Boolean,
    fill: Color,
    colors: KatariColors,
): ButtonColors {
    val (container, content) = when (style) {
        ButtonStyle.Filled -> if (destructive) colors.error to colors.onError else colors.primary to colors.onPrimary
        ButtonStyle.Tonal -> if (destructive) {
            colors.errorContainer to colors.onErrorContainer
        } else {
            colors.secondaryContainer to colors.onSecondaryContainer
        }
        ButtonStyle.Outlined, ButtonStyle.Text -> Color.Transparent to when {
            destructive -> colors.error.readableOn(fill)
            onMedia -> colors.onMedia
            else -> colors.primary.readableOn(fill)
        }
    }
    return ButtonColors(
        containerColor = container,
        contentColor = content,
        disabledContainerColor = if (container == Color.Transparent) Color.Transparent else colors.disabledContainer,
        disabledContentColor = colors.disabledContent,
    )
}

private fun contentPadding(style: ButtonStyle, hasIcon: Boolean): PaddingValues = when {
    style == ButtonStyle.Text -> ButtonDefaults.TextButtonContentPadding
    hasIcon -> ButtonDefaults.ButtonWithIconContentPadding
    else -> ButtonDefaults.ContentPadding
}

// Material 3 Expressive's extra-small button.
private val SmallButtonHeight = 32.dp
private val SmallButtonPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
