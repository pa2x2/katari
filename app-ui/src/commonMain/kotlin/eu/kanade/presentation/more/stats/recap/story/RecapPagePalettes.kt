package eu.kanade.presentation.more.stats.recap.story

import app.katari.presentation.kit.theme.StoryPalette
import com.materialkolor.hct.Hct
import eu.kanade.tachiyomi.ui.stats.recap.cover.RecapCoverColors
import eu.kanade.tachiyomi.ui.stats.recap.story.StatisticsRecapPage
import kotlin.math.abs

/**
 * The colours of a story's [pages], in their order. Deep and pale pages take turns, and no page repeats the hue of the
 * one before. A page about a title takes its cover's colour, or the next of its colours that differs; other pages take
 * turns between the colours of all the story's covers. Where a story has only one colour, or a cover no other, a page
 * takes a hue beside it.
 *
 * @param colors the covers' colours by entry id; a title whose cover has none or isn't loaded counts as no title.
 * @param appSeed the colour of a story whose covers have none.
 */
internal fun recapPagePalettes(
    pages: List<StatisticsRecapPage>,
    colors: Map<Long, RecapCoverColors?>,
    appSeed: Int,
): List<StoryPalette> {
    val storyColors = pages.mapNotNull { page -> page.featured?.let { colors[it.entryId] }?.page?.firstOrNull() }
        .map { PageColor(it) }
        .fold(emptyList<PageColor>()) { distinct, color ->
            if (distinct.any { it.isLike(color) }) distinct else distinct + color
        }
        .let { distinct ->
            if (distinct.size >
                1
            ) {
                distinct
            } else {
                (distinct.singleOrNull() ?: PageColor(appSeed)).andBeside()
            }
        }
    val lastUsed = mutableMapOf<PageColor, Int>()
    var before: PageColor? = null
    return pages.mapIndexed { index, page ->
        val own = page.featured?.let { colors[it.entryId] }?.page.orEmpty().map { PageColor(it) }
        val choices = if (own.isNotEmpty()) {
            own + own.first().andBeside().drop(1)
        } else {
            storyColors.sortedBy { lastUsed[it] ?: -1 }
        }
        val color = choices.firstOrNull { choice -> before?.isLike(choice) != true } ?: choices.first()
        storyColors.firstOrNull { it.isLike(color) }?.let { lastUsed[it] = index }
        before = color
        StoryPalette.fromSeed(color.seedArgb, deep = index % 2 == 0, hueShift = color.hueShift)
    }
}

private data class PageColor(val seedArgb: Int, val hueShift: Double = 0.0) {
    private val hue = (Hct.fromInt(seedArgb).hue + hueShift + FULL_CIRCLE) % FULL_CIRCLE

    fun isLike(other: PageColor): Boolean {
        val apart = abs(hue - other.hue)
        return minOf(apart, FULL_CIRCLE - apart) < LEAST_HUE_STEP
    }

    /** This colour and the hues on either side of it. */
    fun andBeside(): List<PageColor> = listOf(this, copy(hueShift = HUE_BESIDE), copy(hueShift = -HUE_BESIDE))
}

private const val FULL_CIRCLE = 360.0
private const val LEAST_HUE_STEP = 30.0
private const val HUE_BESIDE = 45.0
