package app.katari.entry.interactions.manga.reader.image.filter

import androidx.compose.runtime.compositionLocalOf
import app.katari.core.image.draw.ImageScaling

/**
 * How pages are finished for the screen when they are decoded: the [scaling] that enlarges them and the [sharpening]
 * run over them at their size on screen, from 0 (none) to 1 (strongest).
 */
internal data class PageFilters(val scaling: ImageScaling, val sharpening: Float) {
    companion object {
        /** What hosts of pages other than the reader use. */
        val None = PageFilters(ImageScaling.STANDARD, sharpening = 0f)
    }
}

internal val LocalPageFilters = compositionLocalOf { PageFilters.None }
