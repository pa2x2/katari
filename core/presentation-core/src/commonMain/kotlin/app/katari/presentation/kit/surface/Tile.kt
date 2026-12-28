package app.katari.presentation.kit.surface

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.steppedToward

/** The quiet tile behind an icon or a letter, a step off whatever card, sheet or selected row it sits on. */
@Composable
internal fun Tile(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val surface = currentFill()
    val ink = KatariTheme.colors.onSurface
    val fill = remember(surface, ink) { surface.steppedToward(ink, TILE_CONTRAST) }
    Box(modifier.background(fill, KatariTheme.shapes.small), contentAlignment = Alignment.Center) { content() }
}

private const val TILE_CONTRAST = 1.2
