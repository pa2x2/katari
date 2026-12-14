package app.katari.entry.interactions.manga.reader.image.filter

import androidx.compose.runtime.compositionLocalOf
import app.katari.core.image.draw.ImageScalingFilter

/**
 * The filter pages are scaled up with as they are drawn, or null to scale them plainly, as hosts of pages other than the
 * reader do. Read while drawing, so the filter can come and go without composing the pages again.
 */
internal val LocalPageDrawFilter = compositionLocalOf<() -> ImageScalingFilter?> { { null } }
