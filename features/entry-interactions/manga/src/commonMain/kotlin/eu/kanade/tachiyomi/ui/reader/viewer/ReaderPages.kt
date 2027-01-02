package eu.kanade.tachiyomi.ui.reader.viewer

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import app.katari.entry.interactions.manga.reader.image.filter.LocalPageFilters
import app.katari.entry.interactions.manga.reader.image.filter.PageFilters
import app.katari.entry.interactions.manga.reader.settings.MangaReaderSettingsBindings
import app.katari.entry.interactions.reader.settings.ReadingMode
import app.katari.entry.interactions.runtime.usage.LocalReadingSessionReport
import app.katari.entry.interactions.runtime.usage.ReadingSessionReport
import app.katari.presentation.kit.content.PageBackground
import app.katari.presentation.kit.content.PageCanvas
import eu.kanade.tachiyomi.ui.reader.screen.MangaReaderController
import eu.kanade.tachiyomi.ui.reader.viewer.pager.Content
import eu.kanade.tachiyomi.ui.reader.viewer.pager.PagedViewer
import eu.kanade.tachiyomi.ui.reader.viewer.pager.PagerDirection
import eu.kanade.tachiyomi.ui.reader.viewer.strip.Content
import eu.kanade.tachiyomi.ui.reader.viewer.strip.StripViewer

/**
 * The viewer for [mode], a resolved reading mode, showing the pages for [controller]. [openPageInWebView] opens a
 * page's image address where the platform can, or is null where it can't.
 */
internal fun ReadingMode.viewer(
    controller: MangaReaderController,
    openPageInWebView: ((url: String, sourceId: Long?) -> Unit)?,
): ReaderViewer = when (this) {
    ReadingMode.LEFT_TO_RIGHT -> PagedViewer(controller, PagerDirection.LeftToRight, openPageInWebView)
    ReadingMode.RIGHT_TO_LEFT -> PagedViewer(controller, PagerDirection.RightToLeft, openPageInWebView)
    ReadingMode.VERTICAL -> PagedViewer(controller, PagerDirection.Vertical, openPageInWebView)
    ReadingMode.WEBTOON -> StripViewer(controller, continuous = true, openPageInWebView)
    ReadingMode.CONTINUOUS_VERTICAL -> StripViewer(controller, continuous = false, openPageInWebView)
    ReadingMode.DEFAULT -> error("The reading mode must be resolved before a viewer is made for it")
}

/**
 * [viewer]'s pages on the background, in the colours, scaling and sharpening the reader's settings pick. The background
 * fills what [pagesModifier] keeps the pages off. While [tapZonesHeld], something covers the pages and the tap zones wait
 * to show until it is gone. The pages' problems pause the opening of [sessionReport].
 */
@Composable
internal fun ReaderPages(
    viewer: ReaderViewer,
    settings: MangaReaderSettingsBindings,
    sessionReport: ReadingSessionReport,
    modifier: Modifier = Modifier,
    pagesModifier: Modifier = Modifier,
    tapZonesHeld: Boolean = false,
) {
    val theme by settings.readerTheme.state.collectAsState()
    val grayscale by settings.grayscale.state.collectAsState()
    val inverted by settings.invertedColors.state.collectAsState()
    val scaling by settings.pictureEnhancement.scaling.state.collectAsState()
    val sharpening by settings.pictureEnhancement.sharpening.state.collectAsState()
    val filters = PageFilters(scaling.effectiveValue, sharpening.effectiveValue / MAX_SHARPENING)
    PageCanvas(
        background = pageBackground(theme.effectiveValue),
        grayscale = grayscale.effectiveValue,
        inverted = inverted.effectiveValue,
        modifier = modifier.fillMaxSize(),
    ) {
        CompositionLocalProvider(
            LocalPageFilters provides filters,
            LocalReadingSessionReport provides sessionReport,
        ) {
            // A viewer replacing one of the same class (left to right after right to left, say) must not inherit its
            // composition: effects keyed on the window, such as the one telling the paged viewer it has two panes,
            // would not run again for it
            key(viewer) {
                when (viewer) {
                    is PagedViewer -> viewer.Content(pagesModifier, tapZonesHeld = tapZonesHeld)
                    is StripViewer -> viewer.Content(pagesModifier, tapZonesHeld = tapZonesHeld)
                    else -> error("No content for ${viewer::class.simpleName}")
                }
            }
        }
    }
}

/** Whether the reader theme follows each page's own margins, which the viewers then read from the page. */
internal val MangaReaderSettingsBindings.automaticBackground: Boolean
    get() = readerTheme.current == AUTOMATIC_THEME

/** [automaticBackground] as composition reads it, following changes to the setting. */
@Composable
internal fun MangaReaderSettingsBindings.automaticBackgroundState(): Boolean =
    readerTheme.state.collectAsState().value.effectiveValue == AUTOMATIC_THEME

/** The background the reader theme setting's [readerTheme] value stands for, as the setting numbers them. */
internal fun pageBackground(readerTheme: Int): PageBackground = when (readerTheme) {
    0 -> PageBackground.White
    2 -> PageBackground.Gray
    AUTOMATIC_THEME -> PageBackground.Automatic
    else -> PageBackground.Black
}

private const val AUTOMATIC_THEME = 3

// The sharpening setting's strongest, which runs the sharpening at its full strength
private const val MAX_SHARPENING = 100f
