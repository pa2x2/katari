package app.katari.presentation.kit.content

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.katari.presentation.kit.theme.KatariTheme

/** Badges laid side by side, such as on a list row. */
@Composable
fun BadgeGroup(
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(KatariTheme.spacing.xs),
    ) {
        content()
    }
}

/** What a badge stands for; each tone is a filled container role with its matching content colour. */
enum class BadgeTone {
    Primary,
    Secondary,
    Tertiary,
    Error,

    /** Quiet information beside a stronger badge, such as a duplicate's reasons next to its score. */
    Muted,

    /** Counts and states that should not draw the eye, such as queued work or downloads. */
    Neutral,
}

@Composable
fun Badge(
    text: String,
    modifier: Modifier = Modifier,
    tone: BadgeTone = BadgeTone.Secondary,
    icon: ImageVector? = null,
) {
    BadgeContent(text = text, icon = icon, modifier = modifier, tone = tone)
}

@Composable
fun Badge(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    tone: BadgeTone = BadgeTone.Secondary,
) {
    BadgeContent(text = "", icon = icon, modifier = modifier, tone = tone)
}

/**
 * A badge that says something is there without counting it, such as on a library cover of a film not watched yet. It
 * takes the height of the badges beside it.
 */
@Composable
fun DotBadge(
    contentDescription: String,
    modifier: Modifier = Modifier,
    tone: BadgeTone = BadgeTone.Secondary,
) {
    val height = with(LocalDensity.current) { MaterialTheme.typography.bodySmall.lineHeight.toDp() } +
        BADGE_PADDING_VERTICAL * 2
    Box(
        modifier = modifier
            .height(height)
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center,
    ) {
        // The ring keeps the dot apart from artwork of its own colour, as a badge's text does for the others
        val (color, ringColor) = tone.colors()
        Box(
            Modifier
                .size(DOT_BADGE_SIZE)
                .background(ringColor, KatariTheme.shapes.full)
                .padding(DOT_BADGE_RING)
                .background(color, KatariTheme.shapes.full),
        )
    }
}

/** A small count or dot pinned to a navigation item or icon; [count] null shows only the dot. */
@Composable
fun NotificationBadge(modifier: Modifier = Modifier, count: Int? = null) {
    // Material draws the small dot only when content is null; an empty content lambda still gets the count's size
    androidx.compose.material3.Badge(
        modifier = modifier,
        content = count?.let { { Text(it.toString()) } },
    )
}

/** Pins [badge], such as a [NotificationBadge], to the top end corner of [content], usually an icon. */
@Composable
fun BadgedBox(
    badge: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    androidx.compose.material3.BadgedBox(badge = { badge() }, modifier = modifier) { content() }
}

/** Badge text, optionally led by an icon sized to the text so both badge forms share one height. */
@Composable
private fun BadgeContent(
    text: String,
    icon: ImageVector?,
    modifier: Modifier,
    tone: BadgeTone,
) {
    val (color, contentColor) = tone.colors()
    val iconContentPlaceholder = "[icon]"
    val annotatedText = buildAnnotatedString {
        if (icon != null) appendInlineContent(iconContentPlaceholder)
        append(text)
    }
    val inlineContent = if (icon == null) {
        emptyMap()
    } else {
        mapOf(
            iconContentPlaceholder to InlineTextContent(
                Placeholder(
                    width = MaterialTheme.typography.bodySmall.fontSize,
                    height = MaterialTheme.typography.bodySmall.fontSize,
                    placeholderVerticalAlign = PlaceholderVerticalAlign.Center,
                ),
            ) {
                Icon(
                    imageVector = icon,
                    tint = contentColor,
                    contentDescription = null,
                )
            },
        )
    }

    Text(
        text = annotatedText,
        inlineContent = inlineContent,
        modifier = modifier
            .background(color, KatariTheme.shapes.full)
            .padding(horizontal = 6.dp, vertical = BADGE_PADDING_VERTICAL),
        color = contentColor,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        style = MaterialTheme.typography.bodySmall,
    )
}

/** The badge's fill and what is drawn on it. */
@Composable
private fun BadgeTone.colors(): Pair<Color, Color> {
    val colors = KatariTheme.colors
    return when (this) {
        BadgeTone.Primary -> colors.primary to colors.onPrimary
        BadgeTone.Secondary -> colors.secondary to colors.onSecondary
        BadgeTone.Tertiary -> colors.tertiary to colors.onTertiary
        BadgeTone.Error -> colors.error to colors.onError
        BadgeTone.Muted -> colors.secondaryContainer to colors.onSecondaryContainer
        BadgeTone.Neutral -> colors.surfaceContainerHighest to colors.onSurface
    }
}

private val BADGE_PADDING_VERTICAL = 2.dp
private val DOT_BADGE_SIZE = 16.dp
private val DOT_BADGE_RING = 2.dp
