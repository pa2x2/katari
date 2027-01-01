package app.katari.presentation.kit.content

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.katari.presentation.kit.pointer.pressable
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import app.katari.presentation.kit.theme.style
import tachiyomi.i18n.text.joinToNames

/**
 * A day of a calendar month: its number, or the covers of what comes out that day with the number on them, such as in
 * Upcoming. Today is ringed and days already [past] are dimmed.
 *
 * It is as wide as it is given room, and a day with covers is taller than one without. Up to three [titles] share it as
 * strips side by side; of more, the first two show and the rest are counted. [cover] draws the title at an index of
 * [titles], filling the strip it is given. A screen reader says the number and the titles that show.
 */
@Composable
fun CalendarDayCell(
    day: String,
    today: Boolean,
    past: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    titles: List<String> = emptyList(),
    cover: @Composable (index: Int) -> Unit = {},
) {
    val shape = KatariTheme.shapes.small
    val shown = if (titles.size > MOST_STRIPS) STRIPS_BESIDE_COUNT else titles.size
    val rest = titles.size - shown
    val more = if (rest > MAX_COUNT) "$MAX_COUNT+" else "+$rest".takeIf { rest > 0 }
    Box(
        modifier = modifier
            .clip(shape)
            .pressable(shape = shape, onClick = onClick)
            .then(
                if (today) {
                    Modifier.border(KatariTheme.sizes.border, KatariTheme.colors.onBackground, shape)
                } else {
                    Modifier
                },
            )
            .aspectRatio(if (titles.isEmpty()) 1f else COVERS_RATIO)
            .clearAndSetSemantics {
                contentDescription = (listOf(day) + titles.take(shown) + listOfNotNull(more)).joinToNames()
            },
        contentAlignment = Alignment.Center,
    ) {
        if (titles.isEmpty()) {
            Text(
                text = day,
                role = TextRole.SectionTitle,
                tone = if (past) ContentTone.Secondary else ContentTone.Inherit,
                shrinkTo = TextRole.Badge,
            )
        } else {
            Row(
                modifier = Modifier
                    .matchParentSize()
                    // Today's ring stays on the page's colour, as it may not show on a cover
                    .padding(if (today) KatariTheme.spacing.xxs + KatariTheme.sizes.border else KatariTheme.sizes.none)
                    .clip(KatariTheme.shapes.coverThumbnail),
                horizontalArrangement = Arrangement.spacedBy(KatariTheme.spacing.xxs),
            ) {
                repeat(shown) { index ->
                    Box(Modifier.weight(1f).fillMaxHeight(), propagateMinConstraints = true) { cover(index) }
                }
            }
            val colors = KatariTheme.colors
            Plate(day, colors.background, colors.onBackground, Alignment.TopStart, Alignment.Top)
            more?.let { Plate(it, colors.primary, colors.onPrimary, Alignment.BottomEnd, Alignment.Bottom) }
        }
    }
}

/**
 * A number in a [corner] of the covers, on a fill of its own. At large text sizes it is set smaller, so it neither
 * leaves the day nor reaches the number in the other corner.
 */
@Composable
private fun BoxScope.Plate(text: String, fill: Color, content: Color, corner: Alignment, edge: Alignment.Vertical) {
    // In em, so lines get lower along with smaller letters
    val style = TextRole.Caption.style(MaterialTheme.typography).copy(lineHeight = 1.3.em)
    androidx.compose.material3.Text(
        text = text,
        modifier = Modifier
            .align(corner)
            .fillMaxHeight(PLATE_ROOM)
            .wrapContentHeight(edge)
            .padding(KatariTheme.spacing.xs)
            .background(fill, KatariTheme.shapes.coverThumbnail)
            .padding(horizontal = KatariTheme.spacing.xs, vertical = KatariTheme.sizes.border),
        color = content,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        autoSize = TextAutoSize.StepBased(minFontSize = SMALLEST, maxFontSize = style.fontSize),
        style = style,
    )
}

private const val MOST_STRIPS = 3
private const val STRIPS_BESIDE_COUNT = 2

// Of the day's width to its height: near a cover's own, so a single one is hardly cut
private const val COVERS_RATIO = 0.72f

// Of the day's height
private const val PLATE_ROOM = 0.5f
private val SMALLEST = 6.sp
