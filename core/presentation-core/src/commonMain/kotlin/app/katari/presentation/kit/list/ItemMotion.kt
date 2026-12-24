package app.katari.presentation.kit.list

import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.grid.LazyGridItemScope
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridItemScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.katari.presentation.kit.layout.CardFlow
import app.katari.presentation.kit.theme.KatariTheme

/**
 * Animates a row of a lazy list as the list changes: it moves to its new place and fades in and out, in the app's
 * motion ([KatariTheme.motion]). [moves] and [fades] turn either off, such as for library covers, which only fade.
 */
@Composable
fun LazyItemScope.itemMotion(moves: Boolean = true, fades: Boolean = true): Modifier {
    val motion = KatariTheme.motion
    return Modifier.animateItem(
        fadeInSpec = if (fades) motion.fade() else null,
        placementSpec = if (moves) motion.move() else null,
        fadeOutSpec = if (fades) motion.fade() else null,
    )
}

/** Animates a cell of a lazy grid as the grid changes, as [itemMotion] does a list's row. */
@Composable
fun LazyGridItemScope.itemMotion(moves: Boolean = true, fades: Boolean = true): Modifier {
    val motion = KatariTheme.motion
    return Modifier.animateItem(
        fadeInSpec = if (fades) motion.fade() else null,
        placementSpec = if (moves) motion.move() else null,
        fadeOutSpec = if (fades) motion.fade() else null,
    )
}

/** Animates a card of a [CardFlow] as the flow changes, as [itemMotion] does a list's row. */
@Composable
fun LazyStaggeredGridItemScope.itemMotion(moves: Boolean = true, fades: Boolean = true): Modifier {
    val motion = KatariTheme.motion
    return Modifier.animateItem(
        fadeInSpec = if (fades) motion.fade() else null,
        placementSpec = if (moves) motion.move() else null,
        fadeOutSpec = if (fades) motion.fade() else null,
    )
}
