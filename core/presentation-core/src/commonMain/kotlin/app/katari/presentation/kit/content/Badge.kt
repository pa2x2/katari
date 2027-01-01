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
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import app.katari.presentation.kit.surface.SurfaceContainer
import app.katari.presentation.kit.surface.currentSurfaceContainer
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

/**
 * A short label or count on a small fill, such as a language on a list row or a cover's unread count, led by an
 * optional [icon]. [contentDescription] is what a screen reader says for one whose text needs its picture or its place
 * to be understood, such as "6 unread" for a cover's count.
 */
@Composable
fun Badge(
    text: String,
    modifier: Modifier = Modifier,
    tone: BadgeTone = BadgeTone.Secondary,
    icon: ImageVector? = null,
    contentDescription: String? = null,
) {
    BadgeContent(text = text, icon = icon, contentDescription = contentDescription, modifier = modifier, tone = tone)
}

/** A [Badge] that is only a picture, such as a cover's entry type; a screen reader says its [contentDescription]. */
@Composable
fun Badge(
    icon: ImageVector,
    contentDescription: String,
    modifier: Modifier = Modifier,
    tone: BadgeTone = BadgeTone.Secondary,
) {
    BadgeContent(text = "", icon = icon, contentDescription = contentDescription, modifier = modifier, tone = tone)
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

/**
 * A small count or dot pinned to a navigation item or icon; [count] null shows only the dot, and one past two digits
 * shows as "99+", so the badge stays about as wide as the icon it marks.
 */
@Composable
fun NotificationBadge(modifier: Modifier = Modifier, count: Int? = null) {
    // Material draws the small dot only when content is null; an empty content lambda still gets the count's size
    androidx.compose.material3.Badge(
        modifier = modifier,
        content = count?.let { { Text(if (it > MAX_COUNT) "$MAX_COUNT+" else it.toString()) } },
    )
}

/**
 * Pins [badge], such as a [NotificationBadge], to the top end corner of [content], usually an icon. A count hangs over
 * the corner rather than covering the icon, and the box stays as large as the content.
 */
@Composable
fun BadgedBox(
    badge: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Layout(contents = listOf(content, badge), modifier = modifier) { (contentSlot, badgeSlot), constraints ->
        val contents = contentSlot.map { it.measure(constraints) }
        val badges = badgeSlot.map { it.measure(Constraints()) }
        val width = contents.maxOfOrNull { it.width } ?: constraints.minWidth
        val height = contents.maxOfOrNull { it.height } ?: constraints.minHeight
        layout(width, height) {
            contents.forEach { it.placeRelative(0, 0) }
            badges.forEach { placeBadge(it, cornerX = width, cornerY = 0) }
        }
    }
}

/** Places [badge] over the top end corner of an icon at [cornerX] and [cornerY], with as much of it as fits inside. */
internal fun Placeable.PlacementScope.placeBadge(badge: Placeable, cornerX: Int, cornerY: Int) {
    val overlap = BadgeOverlap.roundToPx()
    badge.placeRelative(
        x = cornerX - overlap.coerceAtMost(badge.width),
        y = cornerY - badge.height + overlap.coerceAtMost(badge.height),
    )
}

/** The highest count a badge about as wide as an icon shows. */
internal const val MAX_COUNT = 99

// A dot fits inside the icon's corner whole, while a count covers only this much of it
private val BadgeOverlap = 8.dp

/** Badge text, optionally led by an icon sized to the text so both badge forms share one height. */
@Composable
private fun BadgeContent(
    text: String,
    icon: ImageVector?,
    contentDescription: String?,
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

    androidx.compose.material3.Text(
        text = annotatedText,
        inlineContent = inlineContent,
        modifier = modifier
            .clearAndSetSemantics {
                // The icon is a character of the text, which would be read out as an unknown one
                if (contentDescription == null) {
                    this.text = AnnotatedString(text)
                } else {
                    this.contentDescription = contentDescription
                }
            }
            .background(color, KatariTheme.shapes.full)
            .padding(horizontal = 6.dp, vertical = BADGE_PADDING_VERTICAL),
        color = contentColor,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        style = MaterialTheme.typography.bodySmall.inDirectionOf(text),
    )
}

/** The badge's fill and what is drawn on it. */
@Composable
internal fun BadgeTone.colors(): Pair<Color, Color> {
    val colors = KatariTheme.colors
    return when (this) {
        BadgeTone.Primary -> colors.primary to colors.onPrimary
        BadgeTone.Secondary -> colors.secondary to colors.onSecondary
        BadgeTone.Tertiary -> colors.tertiary to colors.onTertiary
        BadgeTone.Error -> colors.error to colors.onError
        BadgeTone.Muted -> when (currentSurfaceContainer()) {
            // The fill of a selected chip or tile, which a badge of the same colour would vanish into
            SurfaceContainer.Selected, SurfaceContainer.SecondaryContainer ->
                colors.onSecondaryContainer to colors.secondaryContainer
            else -> colors.secondaryContainer to colors.onSecondaryContainer
        }
        BadgeTone.Neutral -> colors.surfaceContainerHighest to colors.onSurface
    }
}

private val BADGE_PADDING_VERTICAL = 2.dp
private val DOT_BADGE_SIZE = 16.dp
private val DOT_BADGE_RING = 2.dp
