package app.katari.entry.ui.cover

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import app.katari.presentation.kit.content.CoverLettering
import kotlin.math.ceil
import kotlin.math.roundToInt

/**
 * A strip of an entry's cover that fills this element, as on a day of the Upcoming calendar that several titles share.
 * Where the cover is taller than the strip, it shows a part near the top, where most have their picture. [cover] draws
 * the [EntryCover.Book] with the modifier it is given and passes on whether that was drawn from the [title]: then the
 * strip is drawn from it instead, so its letter is whole.
 */
@Composable
fun CoverStrip(
    title: String,
    modifier: Modifier = Modifier,
    cover: @Composable (modifier: Modifier, onSettled: (isDrawnFromTitle: Boolean) -> Unit) -> Unit,
) {
    var isDrawnFromTitle by remember { mutableStateOf(false) }
    Box(modifier.clipToBounds()) {
        cover(
            Modifier.layout { measurable, constraints ->
                val width = maxOf(constraints.maxWidth, ceil(constraints.maxHeight * EntryCover.Book.ratio).toInt())
                val picture = measurable.measure(Constraints(minWidth = width, maxWidth = width))
                layout(constraints.maxWidth, constraints.maxHeight) {
                    picture.place(
                        x = (constraints.maxWidth - picture.width) / 2,
                        y = ((constraints.maxHeight - picture.height) * STRIP_FROM).roundToInt(),
                    )
                }
            },
        ) { isDrawnFromTitle = it }
        if (isDrawnFromTitle) {
            Image(
                painter = rememberEntryTitleCover(title, CoverLettering.Initial),
                contentDescription = null,
                modifier = Modifier.matchParentSize(),
            )
        }
    }
}

private const val STRIP_FROM = 0.3f
