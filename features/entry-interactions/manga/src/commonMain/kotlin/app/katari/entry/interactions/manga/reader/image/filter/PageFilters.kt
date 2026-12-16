package app.katari.entry.interactions.manga.reader.image.filter

import androidx.compose.runtime.compositionLocalOf
import app.katari.core.image.draw.ImageScaling
import app.katari.core.image.draw.sharpens

/**
 * How pages are finished for the screen when they are decoded: the [scaling] that enlarges them and the [sharpening]
 * run over them at their size on screen, from 0 (none) to 1 (strongest).
 */
internal data class PageFilters(val scaling: ImageScaling, val sharpening: Float) {
    /**
     * Whether these change a page from how its decoded pixels look drawn scaled to the screen, [enlarged] when each of
     * those pixels covers more than a screen pixel.
     */
    fun change(enlarged: Boolean): Boolean = sharpens(sharpening) || (enlarged && scaling.filtered)

    companion object {
        /** What hosts of pages other than the reader use. */
        val None = PageFilters(ImageScaling.STANDARD, sharpening = 0f)
    }
}

internal val LocalPageFilters = compositionLocalOf { PageFilters.None }
