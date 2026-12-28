package app.katari.presentation.kit.surface

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import app.katari.presentation.kit.focus.FocusPlaceKind
import app.katari.presentation.kit.layout.LocalBookHeight
import app.katari.presentation.kit.layout.ShelfMetrics
import app.katari.presentation.kit.selection.secondaryClickAsLongClick
import app.katari.presentation.kit.selection.selectionWords
import app.katari.presentation.kit.theme.KatariTheme

/**
 * A book standing on a shelf of a [app.katari.presentation.kit.layout.ShelfGrid], around a [BookSpine] or, with the
 * [facingRatio] of its width to its height, around a cover that faces out, such as the title read last. A [selected] one
 * is pulled up from between its neighbours. A screen reader says [title] and then [status], such as that it is in the
 * library already, as a spine shows that only by its colours. Covers in a grid are in a [CoverCell].
 */
@Composable
fun ShelfBook(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    onLongClick: (() -> Unit)? = null,
    status: String? = null,
    facingRatio: Float? = null,
    content: @Composable () -> Unit,
) {
    val height = LocalBookHeight.current
    val lift by animateDpAsState(
        targetValue = if (selected) ShelfMetrics.raise else KatariTheme.sizes.none,
        animationSpec = KatariTheme.motion.moveSmall(),
    )
    ProvideCoverStage { stage ->
        Box(
            modifier = modifier
                .then(stage)
                .placeOnShelf(if (facingRatio == null) ShelfMetrics.spine else height * facingRatio)
                .offset { IntOffset(0, -lift.roundToPx()) },
            contentAlignment = Alignment.BottomStart,
        ) {
            Surface(
                onClick = onClick,
                onLongClick = onLongClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .secondaryClickAsLongClick(onLongClick)
                    .selectionWords(selected),
                container = SurfaceContainer.None,
                shape = if (facingRatio == null) KatariTheme.shapes.spine else KatariTheme.shapes.cover,
                focusPlace = FocusPlaceKind.ListItem,
            ) {
                Box {
                    Box(
                        Modifier.matchParentSize().semantics {
                            contentDescription = title
                            if (status != null) stateDescription = status
                        },
                    )
                    content()
                }
            }
        }
    }
}

/**
 * The room a book [width] wide takes, down to the bottom of the board it stands on. It stands at the start of what the
 * shelf gives it, as a book that faces out is narrower than the whole spines it takes the place of.
 */
@Composable
internal fun Modifier.placeOnShelf(width: Dp): Modifier = this
    .wrapContentWidth(Alignment.Start)
    .width(width)
    .height(ShelfMetrics.raise + LocalBookHeight.current + ShelfMetrics.underBooks)
    .padding(bottom = ShelfMetrics.underBooks)
