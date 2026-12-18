package app.katari.entry.interactions.manga.reader.image.background

import app.katari.entry.interactions.manga.reader.image.layout.PageImageLayout
import app.katari.entry.interactions.manga.reader.image.source.PageImage
import app.katari.presentation.kit.pager.PageLeafSides

/** The colour along each side of a page as shown, or null on a side whose colour changes along it. */
internal data class PageEdges(val left: Int?, val top: Int?, val right: Int?, val bottom: Int?)

/** The [PageEdges] of [image] as a paged viewer's [layout] shows it, or null without the decode it opened with. */
internal fun PageImage.Still.edges(layout: PageImageLayout): PageEdges? = readShownPixels(layout) { pixels ->
    with(pixels) {
        PageEdges(
            left = sideColor(height) { this[0, it] },
            top = sideColor(width) { this[it, 0] },
            right = sideColor(height) { this[width - 1, it] },
            bottom = sideColor(width) { this[it, height - 1] },
        )
    }
}

/**
 * The sides of the page that run on into what surrounds it: the page's own [background] where it has one, else the
 * [paper] it is read on. A gradient's colour at the top and bottom is the one beside those sides, and its colours down
 * the left and right only pass for one colour when they are all close.
 */
internal fun PageEdges.seamlessOn(background: PageBackground?, paper: Int): PageLeafSides {
    val (above, below) = when (background) {
        null -> paper to paper
        is PageBackground.Solid -> background.argb to background.argb
        is PageBackground.Gradient -> background.argb.first() to background.argb.last()
    }
    val beside = when (background) {
        is PageBackground.Gradient -> above.takeIf { background.argb.all { it.isCloseColor(above) } }
        else -> above
    }
    fun runsOn(edge: Int?, around: Int?) = edge != null && around != null && edge.isCloseColor(around)
    return PageLeafSides(
        left = runsOn(left, beside),
        top = runsOn(top, above),
        right = runsOn(right, beside),
        bottom = runsOn(bottom, below),
    )
}

// The colour most of a side's samples are near, when no more than a stray one, such as a speck of dust, isn't
private fun sideColor(length: Int, at: (Int) -> Int): Int? {
    val samples = List(SIDE_SAMPLES) { at((it.toLong() * (length - 1) / (SIDE_SAMPLES - 1)).toInt()) }
    val color = samples.medianColor()
    return color.takeIf { samples.count { !it.isCloseColor(color) } <= STRAY_SAMPLES }
}

private const val SIDE_SAMPLES = 48
private const val STRAY_SAMPLES = 1
