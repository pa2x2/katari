package app.katari.presentation.kit.list

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import app.katari.presentation.kit.content.LibraryMetrics
import app.katari.presentation.kit.content.entryCoverScale
import app.katari.presentation.kit.focus.FocusPlaceKind
import app.katari.presentation.kit.pointer.clickTarget
import app.katari.presentation.kit.selection.secondaryClickAsLongClick
import app.katari.presentation.kit.selection.selectionWords
import app.katari.presentation.kit.surface.SelectionFill
import app.katari.presentation.kit.theme.KatariTheme

/**
 * The cover slot of a [CoverRow]. [Book] fits one portrait shape, so posters and book covers line up. [Wide] is for
 * lists that mix landscape covers with book covers, such as anime stills among manga: it is as wide as
 * [LibraryMetrics.rowWideCoverSlot], and the cover is centred in it, so titles still line up. [Still] holds a
 * chapter's still in a [ChapterPreview] instead of the cover, such as an update that has one: it is
 * [LibraryMetrics.rowStill], so that row's lines start further in than its neighbours'.
 */
enum class CoverRowSlot { Book, Wide, Still }

/**
 * A row led by an entry's cover, such as an update or a history item. [cover] draws the image filling the thumbnail
 * slot; in a [CoverRowSlot.Wide] slot, it draws a book cover at the slot's height and a wide one at its width. [lines]
 * are the title and details beside it, and [trailing] is an action at the end. [leading] sits before the cover, such as
 * a title's rank.
 *
 * A [nested] row continues the row above it, such as a chapter of an expanded group: it sits tighter, though never
 * lower than a touch target, so each one stays easy to hit. Without a [cover] its lines start where the cover rows'
 * lines do; with one, such as the chapter's still, it leads the row as on any other.
 *
 * A [done] row, such as a read update, fades its cover. Its [lines] take the tone for what is done themselves, and the
 * [RowGroupItem] around it is done too.
 *
 * Entries to choose between by their cover, such as a migration's candidates or a title's possible duplicates, go
 * through [coverChoiceItems] instead.
 */
@Composable
fun CoverRow(
    cover: (@Composable () -> Unit)?,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    leading: (@Composable () -> Unit)? = null,
    coverSlot: CoverRowSlot = CoverRowSlot.Book,
    nested: Boolean = cover == null,
    done: Boolean = false,
    trailing: (@Composable () -> Unit)? = null,
    lines: @Composable ColumnScope.() -> Unit,
) {
    val spacing = KatariTheme.spacing
    val coverSize = coverRowCoverSize(coverSlot)
    SelectionFill(selected = selected, modifier = modifier) {
        TrailingControlsLayout(
            modifier = Modifier
                .then(
                    if (onClick != null || onLongClick != null) {
                        Modifier
                            .secondaryClickAsLongClick(onLongClick)
                            .clickTarget(place = FocusPlaceKind.ListItem)
                            .selectionWords(selected)
                            .combinedClickable(onLongClick = onLongClick, onClick = { onClick?.invoke() })
                    } else {
                        Modifier.focusableToReorder()
                    },
                )
                .then(if (nested) Modifier.heightIn(min = KatariTheme.sizes.touchTarget) else Modifier)
                .padding(
                    start = if (cover == null) coverRowLinesStart(coverSlot) else spacing.m,
                    end = spacing.m,
                    top = if (nested) spacing.xs else spacing.s,
                    bottom = if (nested) spacing.xs else spacing.s,
                ),
            leading = {
                if (leading != null || cover != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (leading != null) {
                            leading()
                            Spacer(Modifier.width(spacing.m))
                        }
                        if (cover != null) {
                            Box(
                                modifier = Modifier.size(coverSize).donePicture(done),
                                contentAlignment = Alignment.Center,
                            ) { cover() }
                        }
                    }
                }
            },
            words = {
                Column(
                    modifier = Modifier.padding(
                        start = if (cover == null) KatariTheme.sizes.none else spacing.l,
                        end = spacing.l,
                    ),
                    content = lines,
                )
            },
            trailing = { if (trailing != null) RowTrailing(trailing) },
            leadingGap = KatariTheme.sizes.none,
            trailingGap = KatariTheme.sizes.none,
        )
    }
}

@Composable
private fun coverRowCoverSize(coverSlot: CoverRowSlot): DpSize {
    val coverScale = entryCoverScale()
    return when (coverSlot) {
        CoverRowSlot.Book -> LibraryMetrics.rowCover
        CoverRowSlot.Wide -> LibraryMetrics.rowWideCoverSlot
        CoverRowSlot.Still -> LibraryMetrics.rowStill
    }.let { DpSize(it.width * coverScale, it.height * coverScale) }
}

/** Where a [CoverRow]'s lines start, for rows that continue one, such as its parts unfolded under it. */
@Composable
internal fun coverRowLinesStart(coverSlot: CoverRowSlot = CoverRowSlot.Book): Dp =
    KatariTheme.spacing.m + coverRowCoverSize(coverSlot).width + KatariTheme.spacing.l
