package app.katari.presentation.kit.surface

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import app.katari.presentation.kit.content.SpineTitle
import app.katari.presentation.kit.feedback.HoverTooltip
import app.katari.presentation.kit.layout.LocalBookHeight
import app.katari.presentation.kit.layout.ShelfMetrics
import app.katari.presentation.kit.layout.booksHoldFootAndAction
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.readableOn

/** What a [BookSpine] is covered in. */
enum class SpineCover {
    /** A strip of its picture, which isn't there yet. */
    Loading,

    /** A strip of its picture, darkened so the title reads on any of them. */
    Picture,

    /** The theme's colours, as it has no picture. */
    Plain,
}

/**
 * The back of a book on a shelf: its [title] from top to bottom over [picture], which is drawn with the colour filter it
 * is given and fills the spine. A title too long for two lines is cut, and shows whole under a mouse. [foot] is what
 * stands under the title, such as a [app.katari.presentation.kit.content.SpineBadge], and [action] what can be done with
 * the book, such as a small [app.katari.presentation.kit.button.ResumeButton], below that. Books too short for both and a
 * readable title have the action alone. A [faded] one recedes, such as a
 * title of a source's catalog that is in the library already. Books differ a little in height, each always by the same.
 * A spine still to come is a [BlankSpine].
 */
@Composable
fun BookSpine(
    title: String,
    cover: SpineCover,
    modifier: Modifier = Modifier,
    faded: Boolean = false,
    foot: (@Composable () -> Unit)? = null,
    action: (@Composable () -> Unit)? = null,
    picture: @Composable BoxScope.(ColorFilter?) -> Unit = {},
) {
    val colors = KatariTheme.colors
    var cut by remember { mutableStateOf(false) }
    val plainLetters = colors.onSecondaryContainer.readableOn(colors.secondaryContainer, PLAIN_CONTRAST)
    val fill = if (cover == SpineCover.Plain) {
        // A middle grey has no colour that far from it, so there the fill moves
        colors.secondaryContainer.readableOn(plainLetters, PLAIN_CONTRAST)
    } else {
        colors.surfaceContainerHighest
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(LocalBookHeight.current * heightShare(title))
            .clip(KatariTheme.shapes.spine)
            .background(if (faded) colors.surfaceContainer else fill),
    ) {
        Box(Modifier.matchParentSize().alpha(if (faded) FADED_ALPHA else 1f)) {
            Box(Modifier.matchParentSize().background(fill))
            picture(if (faded) null else DarkenedPicture)
            Box(Modifier.matchParentSize().background(RoundedBack))
        }
        Column(Modifier.matchParentSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            SpineTitle(
                title = title,
                color = when {
                    faded || cover == SpineCover.Loading -> colors.onSurface
                    cover == SpineCover.Plain -> plainLetters
                    else -> Color.White
                },
                shadowed = cover == SpineCover.Picture && !faded,
                onCut = { cut = it },
                modifier = Modifier.weight(1f).fillMaxWidth().padding(
                    start = KatariTheme.spacing.xs,
                    end = KatariTheme.spacing.xs,
                    top = KatariTheme.spacing.s,
                    bottom = KatariTheme.spacing.xs,
                ),
            )
            val footShown = foot?.takeIf { action == null || booksHoldFootAndAction() }
            if (footShown != null || action != null) {
                Column(
                    modifier = Modifier.padding(bottom = KatariTheme.spacing.s),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.xs),
                ) {
                    footShown?.invoke()
                    action?.invoke()
                }
            }
        }
        if (cut) {
            Box(Modifier.matchParentSize()) {
                HoverTooltip(title) { Box(Modifier.fillMaxSize()) }
            }
        }
    }
}

/**
 * The place of a book still to come on a shelf of a [app.katari.presentation.kit.layout.ShelfGrid], such as while a
 * catalog's next page loads; [index] says which, so blank ones differ in height too.
 */
@Composable
fun BlankSpine(index: Int, modifier: Modifier = Modifier) {
    Box(modifier.placeOnShelf(), contentAlignment = Alignment.BottomCenter) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(LocalBookHeight.current * HEIGHT_SHARES[index.mod(HEIGHT_SHARES.size)])
                .background(KatariTheme.colors.placeholder, KatariTheme.shapes.spine),
        )
    }
}

@Composable
private fun heightShare(title: String): Float =
    remember(title) { HEIGHT_SHARES[title.hashCode().mod(HEIGHT_SHARES.size)] }

private val HEIGHT_SHARES = listOf(1f, 0.94f, 0.97f, 0.9f, 0.985f)

/** Keeps white letters readable on a white picture, and a colourful picture colourful although it is darker. */
private val DarkenedPicture: ColorFilter = ColorFilter.colorMatrix(
    ColorMatrix().apply {
        setToSaturation(PICTURE_SATURATION)
        timesAssign(ColorMatrix().apply { setToScale(PICTURE_LIGHT, PICTURE_LIGHT, PICTURE_LIGHT, 1f) })
    },
)
private const val PICTURE_SATURATION = 1.3f
private const val PICTURE_LIGHT = 0.46f

/** Light on a rounded back from the start side, and the shade between it and its neighbours. */
private val RoundedBack: Brush = Brush.horizontalGradient(
    0f to Color.Black.copy(alpha = 0.34f),
    0.2f to Color.White.copy(alpha = 0.12f),
    0.45f to Color.Transparent,
    1f to Color.Black.copy(alpha = 0.3f),
)

/** More than text needs on a flat fill: the letters lie on their side and the shade of the back takes some away. */
private const val PLAIN_CONTRAST = 7.0

private const val FADED_ALPHA = 0.2f
