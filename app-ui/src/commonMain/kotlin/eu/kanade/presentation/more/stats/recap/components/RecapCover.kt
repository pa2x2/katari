package eu.kanade.presentation.more.stats.recap.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import app.katari.entry.ui.cover.EntryCover
import app.katari.presentation.kit.content.CoverFrame
import app.katari.presentation.kit.content.CoverLettering
import app.katari.presentation.kit.layout.BoxWithConstraints
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import coil3.request.crossfade
import eu.kanade.presentation.more.stats.recap.motion.recapSet
import eu.kanade.tachiyomi.ui.stats.recap.story.StatisticsRecapTitle
import kotlin.math.ceil
import kotlin.math.roundToInt

/**
 * A title's cover as recap pages show it: lifted off the page, and holdable to hide the title. A page that doesn't name
 * the title says with [lettering] that a missing cover does.
 */
@Composable
internal fun RecapCover(
    title: StatisticsRecapTitle,
    width: Dp,
    modifier: Modifier = Modifier,
    lettering: CoverLettering = CoverLettering.Initial,
) {
    CoverImage(
        title,
        lettering = lettering,
        contentDescription = title.title,
        modifier = modifier
            .recapTitleTarget(title.entryId)
            .width(width)
            .storyCoverFrame(width),
    )
}

/** A cover as wide as [widest], or as the height left for it allows when a long name under it takes the room. */
@Composable
internal fun RecapRoomyCover(
    title: StatisticsRecapTitle,
    widest: Dp,
    modifier: Modifier = Modifier,
    coverModifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier) {
        RecapCover(title, width = minOf(widest, maxHeight * COVER_RATIO), modifier = coverModifier)
    }
}

/** The one cover a page is about, which drops in and settles, up to [widest]. */
@Composable
internal fun ColumnScope.RecapSettlingCover(title: StatisticsRecapTitle, widest: Dp) {
    RecapRoomyCover(title, widest, Modifier.weight(1f, fill = false), Modifier.recapSet())
}

/** A strip of a title's cover that fills this element, as on a book lying down. */
@Composable
internal fun RecapCoverStrip(title: StatisticsRecapTitle, modifier: Modifier = Modifier) {
    var isDrawnFromTitle by remember(title.cover) { mutableStateOf(false) }
    // The letter of a cover drawn from the title is in its middle
    val from = if (isDrawnFromTitle) 0.5f else STRIP_FROM
    Box(modifier.clipToBounds()) {
        CoverImage(
            title,
            contentDescription = null,
            onSettled = { isDrawnFromTitle = it },
            modifier = Modifier.layout { measurable, constraints ->
                val width = maxOf(constraints.maxWidth, ceil(constraints.maxHeight * COVER_RATIO).toInt())
                val cover = measurable.measure(Constraints(minWidth = width, maxWidth = width))
                layout(constraints.maxWidth, constraints.maxHeight) {
                    cover.place(
                        x = (constraints.maxWidth - cover.width) / 2,
                        y = ((constraints.maxHeight - cover.height) * from).roundToInt(),
                    )
                }
            },
        )
    }
}

@Composable
private fun CoverImage(
    title: StatisticsRecapTitle,
    contentDescription: String?,
    modifier: Modifier,
    lettering: CoverLettering = CoverLettering.Initial,
    onSettled: (isDrawnFromTitle: Boolean) -> Unit = {},
) {
    val loads = LocalRecapCoverLoads.current
    val load = remember { Any() }
    if (loads != null) {
        remember(loads, load) { loads.started(load) }
        DisposableEffect(loads, load) { onDispose { loads.settled(load) } }
    }
    val context = LocalPlatformContext.current
    EntryCover.Book(
        // A page is captured as soon as its covers are there, which would catch them still fading in.
        data = if (loads == null) {
            title.cover
        } else {
            remember(title.cover) { ImageRequest.Builder(context).data(title.cover).crossfade(false).build() }
        },
        title = title.title,
        lettering = lettering,
        contentDescription = contentDescription,
        frame = CoverFrame.None,
        onSettled = {
            loads?.settled(load)
            onSettled(it)
        },
        modifier = modifier,
    )
}

/** Width of a cover against its height. */
internal const val COVER_RATIO = 2f / 3f

/** How far down a cover its strip is taken from: most covers have their picture above the middle. */
private const val STRIP_FROM = 0.3f
