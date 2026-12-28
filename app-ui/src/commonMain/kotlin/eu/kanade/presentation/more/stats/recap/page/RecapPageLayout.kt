package eu.kanade.presentation.more.stats.recap.page

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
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
 * @param pictureArrangement where the picture sits upright.
 * @param bookPicture where it sits on its page of an open book.
 */
@Composable
internal fun RecapPageLayout(
    head: (@Composable ColumnScope.() -> Unit)? = null,
    foot: (@Composable ColumnScope.() -> Unit)? = null,
    behind: @Composable BoxScope.() -> Unit = {},
    pictureArrangement: Arrangement.Vertical = Arrangement.Bottom,
    bookPicture: RecapBookPicture = RecapBookPicture.Middle,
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
    val form = LocalRecapPageForm.current
    val sides = PaddingValues(horizontal = form.sideMargin)
    val bookEnds = PaddingValues(vertical = StoryMetrics.bookEndMargin)
    if (form.isBook) {
        Row(Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f).fillMaxHeight()) {
                behind()
                Column(
                    modifier = Modifier.fillMaxSize().padding(sides)
                        .then(if (bookPicture == RecapBookPicture.WholePage) Modifier else Modifier.padding(bookEnds)),
                    verticalArrangement = if (bookPicture == RecapBookPicture.Foot) {
                        Arrangement.Bottom
                    } else {
                        Arrangement.Center
                    },
                    horizontalAlignment = pictureAlignment,
                    content = picture,
                )
            }
            Column(
                modifier = Modifier.weight(1f).fillMaxHeight().padding(sides).padding(bookEnds),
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
                modifier = Modifier.fillMaxSize().padding(sides)
                    .padding(top = StoryMetrics.pageTop, bottom = StoryMetrics.pageBottom),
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

/** Where a picture sits on its page of an open book. */
internal enum class RecapBookPicture {
    Middle,

    /** For what lies or stands on a floor. */
    Foot,

    /** From the top of the page to its foot, without margins there. */
    WholePage,
}
