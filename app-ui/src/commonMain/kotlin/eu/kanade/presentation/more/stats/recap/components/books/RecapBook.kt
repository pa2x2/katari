package eu.kanade.presentation.more.stats.recap.components.books

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import app.katari.presentation.kit.content.StoryLetterRole
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.StoryBookColors
import app.katari.presentation.kit.theme.TextRole
import eu.kanade.presentation.more.stats.recap.StoryMetrics
import eu.kanade.presentation.more.stats.recap.components.LocalRecapBookColors
import eu.kanade.presentation.more.stats.recap.components.LocalRecapPalette
import eu.kanade.presentation.more.stats.recap.components.RecapCoverStrip
import eu.kanade.presentation.more.stats.recap.components.recapTitleTarget
import eu.kanade.presentation.more.stats.recap.motion.RecapLetters
import eu.kanade.presentation.more.stats.recap.motion.RecapText
import eu.kanade.tachiyomi.ui.stats.recap.story.StatisticsRecapTitle

/**
 * A title as a closed book lying on its side, in its cover's colour with a strip of the cover, its name as large as the
 * book's [thickness] allows, and its [time] when given.
 *
 * @param title null for a title that is hidden: a blank book.
 */
@Composable
internal fun RecapBook(
    title: StatisticsRecapTitle?,
    thickness: Dp,
    modifier: Modifier = Modifier,
    time: String? = null,
) {
    val book = modifier
        .height(thickness)
        .shadow(elevation = StoryMetrics.bookEdge * 2, shape = BookShape)
        .clip(BookShape)
    if (title == null) {
        Row(book.background(LocalRecapPalette.current.inkTrack).bookEdges()) {}
        return
    }
    val thick = thickness > StoryMetrics.thickBook
    val strip = (thickness * STRIP_SHARE).coerceIn(
        StoryMetrics.coverStripMin,
        if (thick) StoryMetrics.coverStripMaxThick else StoryMetrics.coverStripMax,
    )
    Row(
        modifier = book
            .recapTitleTarget(title.entryId)
            .background(recapBookColor(title))
            .bookEdges()
            .padding(end = StoryMetrics.pageGap),
        horizontalArrangement = Arrangement.spacedBy(if (thick) StoryMetrics.pageGap else StoryMetrics.bookGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RecapCoverStrip(title, Modifier.width(strip).fillMaxHeight())
        val name: @Composable (Modifier) -> Unit = {
            RecapLetters(title.title, StoryLetterRole.Boxed, it, tone = ContentTone.OnMedia)
        }
        val timeText: @Composable () -> Unit = {
            time?.let { RecapText(it, role = TextRole.Caption, tone = ContentTone.OnMedia, maxLines = 1) }
        }
        if (thick) {
            Column(verticalArrangement = Arrangement.Center, modifier = Modifier.weight(1f)) {
                name(Modifier.weight(1f, fill = false).fillMaxWidth())
                timeText()
            }
        } else {
            name(Modifier.weight(1f).padding(vertical = StoryMetrics.bookEdge * 2).fillMaxHeight())
            timeText()
        }
    }
}

/** The colour of [title]'s closed book: its cover's, or the page's accent until that is known. */
@Composable
@ReadOnlyComposable
internal fun recapBookColor(title: StatisticsRecapTitle): Color = StoryBookColors.cover(
    LocalRecapBookColors.current[title.entryId] ?: LocalRecapPalette.current.accent.toArgb(),
)

/** The light on a lying book's top edge and the shade along its foot. */
internal fun Modifier.bookEdges(): Modifier = drawWithContent {
    drawContent()
    val shade = StoryMetrics.bookShade.toPx()
    drawRect(StoryBookColors.topEdge, size = size.copy(height = StoryMetrics.bookEdge.toPx()))
    drawRect(
        Brush.verticalGradient(
            listOf(Color.Transparent, StoryBookColors.bottomEdge),
            startY = size.height - shade,
            endY = size.height,
        ),
        topLeft = Offset(0f, size.height - shade),
        size = size.copy(height = shade),
    )
}

private val BookShape = RoundedCornerShape(StoryMetrics.bookCorner)

/** Width of the cover's strip against the book's thickness. */
private const val STRIP_SHARE = 0.62f
