package app.katari.presentation.kit.surface

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import app.katari.presentation.kit.pointer.pressable
import app.katari.presentation.kit.progress.LinearProgressIndicator
import app.katari.presentation.kit.theme.KatariTheme

/** Where a [LeadArtwork] sits. */
sealed interface LeadArtworkPlace {
    /** In the content, as a card of its own. */
    data object Card : LeadArtworkPlace

    /**
     * At the top of the window under a transparent app bar [barHeight] tall, reaching past the content's sides by
     * [bleed]. It fades into the background behind the bar, whose icons then read over any picture.
     */
    data class UnderAppBar(val barHeight: Dp, val bleed: PaddingValues) : LeadArtworkPlace
}

/**
 * Landscape artwork leading a page at the page's full width, such as a film's still above its title. [image] draws it
 * with the modifier it is given. [progress] (0..1) says along its bottom edge how far the person got through what it
 * pictures.
 */
@Composable
fun LeadArtwork(
    place: LeadArtworkPlace,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    progress: Float? = null,
    image: @Composable (Modifier) -> Unit,
) {
    val shape = if (place == LeadArtworkPlace.Card) KatariTheme.shapes.large else KatariTheme.shapes.none
    val placed = when (place) {
        LeadArtworkPlace.Card -> modifier.fillMaxWidth().clip(shape)
        is LeadArtworkPlace.UnderAppBar -> modifier.bleedSideways(place.bleed).fillMaxWidth()
    }
    Box(
        modifier = placed
            .aspectRatio(LEAD_ARTWORK_RATIO)
            .pressable(shape = shape, role = Role.Button, onClick = onClick),
    ) {
        image(Modifier.fillMaxSize())
        if (place is LeadArtworkPlace.UnderAppBar) {
            val background = KatariTheme.colors.background
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(place.barHeight * BAR_FADE_REACH)
                    .background(
                        Brush.verticalGradient(
                            0f to background.copy(alpha = BAR_FADE_ALPHA),
                            1f / BAR_FADE_REACH to background.copy(alpha = BAR_FADE_EDGE_ALPHA),
                            1f to Color.Transparent,
                        ),
                    ),
            )
        }
        if (progress != null) {
            LinearProgressIndicator(
                modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth(),
                progress = { progress },
            )
        }
    }
}

private const val LEAD_ARTWORK_RATIO = 16f / 9f
private const val BAR_FADE_ALPHA = 0.85f

// At the bar's lower edge, below its icons, and how many bars tall the whole fade is
private const val BAR_FADE_EDGE_ALPHA = 0.55f
private const val BAR_FADE_REACH = 1.75f
