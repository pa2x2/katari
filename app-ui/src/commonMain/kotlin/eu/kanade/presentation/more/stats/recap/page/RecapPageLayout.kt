package eu.kanade.presentation.more.stats.recap.page

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import app.katari.presentation.kit.theme.KatariTheme
import eu.kanade.presentation.more.stats.recap.StoryMetrics

/**
 * A page's parts: its [picture] between its [head] and its [foot] upright, or beside both of them in an open book. The
 * words take the height they need and the picture gets what is left, so a picture has to fit any height.
 *
 * @param behind drawn over the picture's whole page, margins included, behind everything else.
 * @param pictureArrangement where the picture sits upright; in a book it's always in the middle.
 */
@Composable
internal fun RecapPageLayout(
    head: (@Composable ColumnScope.() -> Unit)? = null,
    foot: (@Composable ColumnScope.() -> Unit)? = null,
    behind: @Composable BoxScope.() -> Unit = {},
    pictureArrangement: Arrangement.Vertical = Arrangement.Bottom,
    pictureAlignment: Alignment.Horizontal = Alignment.Start,
    gap: Dp = StoryMetrics.pageGap,
    picture: @Composable ColumnScope.() -> Unit,
) {
    val words: @Composable (@Composable ColumnScope.() -> Unit) -> Unit = { content ->
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.s),
            content = content,
        )
    }
    if (LocalRecapPageForm.current.isBook) {
        Row(Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f).fillMaxHeight()) {
                behind()
                Column(
                    modifier = Modifier.fillMaxSize().padding(
                        start = StoryMetrics.bookPictureMargin,
                        end = StoryMetrics.bookPictureMargin,
                        top = StoryMetrics.bookTop,
                        bottom = StoryMetrics.bookPictureBottom,
                    ),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = pictureAlignment,
                    content = picture,
                )
            }
            Column(
                modifier = Modifier.weight(1f).fillMaxHeight().padding(
                    start = StoryMetrics.bookWordsMargin,
                    end = StoryMetrics.bookWordsMargin,
                    top = StoryMetrics.bookTop,
                    bottom = StoryMetrics.pageBottom,
                ),
                verticalArrangement = Arrangement.spacedBy(StoryMetrics.bookWordsGap, Alignment.CenterVertically),
            ) {
                head?.let { words(it) }
                foot?.let { words(it) }
            }
        }
    } else {
        Box(Modifier.fillMaxSize()) {
            behind()
            Column(
                modifier = Modifier.fillMaxSize().padding(
                    start = StoryMetrics.pageSideMargin,
                    end = StoryMetrics.pageSideMargin,
                    top = StoryMetrics.pageTop,
                    bottom = StoryMetrics.pageBottom,
                ),
                verticalArrangement = Arrangement.spacedBy(gap),
            ) {
                head?.let { words(it) }
                Column(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    verticalArrangement = pictureArrangement,
                    horizontalAlignment = pictureAlignment,
                    content = picture,
                )
                foot?.let { words(it) }
            }
        }
    }
}
