package app.katari.presentation.kit.surface

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import app.katari.presentation.kit.theme.KatariTheme

/** Fades a picture into the background behind a transparent app bar [barHeight] tall, whose icons then read over it. */
@Composable
internal fun AppBarFade(barHeight: Dp) {
    val background = KatariTheme.colors.background
    Box(
        Modifier
            .fillMaxWidth()
            .height(barHeight * BAR_FADE_REACH)
            .background(
                Brush.verticalGradient(
                    0f to background.copy(alpha = BAR_FADE_ALPHA),
                    1f / BAR_FADE_REACH to background.copy(alpha = BAR_FADE_EDGE_ALPHA),
                    1f to Color.Transparent,
                ),
            ),
    )
}

private const val BAR_FADE_ALPHA = 0.85f

// At the bar's lower edge, below its icons, and how many bars tall the whole fade is
private const val BAR_FADE_EDGE_ALPHA = 0.55f
private const val BAR_FADE_REACH = 1.75f
