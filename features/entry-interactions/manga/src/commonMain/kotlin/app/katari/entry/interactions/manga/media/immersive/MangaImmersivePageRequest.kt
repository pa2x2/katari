package app.katari.entry.interactions.manga.media.immersive

import app.katari.entry.interactions.manga.reader.image.layout.PageImageLayout
import eu.kanade.tachiyomi.ui.reader.viewer.page.PageRequest

// A page alone, whole and as it is: the feed has no spreads, crop or background settings
internal val ImmersivePageRequest = PageRequest(
    cropBorders = false,
    automaticBackground = false,
    backgroundBesidePage = false,
    readsEdges = false,
    layout = { _, _ -> PageImageLayout.Whole },
    // Opening reads no pixels without crop, background or edges
    fittedScale = { _, _ -> null },
    decodeUrgency = { 0 },
    enhancer = { null },
)
