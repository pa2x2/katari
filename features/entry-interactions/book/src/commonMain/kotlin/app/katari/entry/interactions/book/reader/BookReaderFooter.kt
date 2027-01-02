package app.katari.entry.interactions.book.reader

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import app.katari.core.platform.power.PowerSource
import app.katari.core.platform.time.SystemClockFormat
import app.katari.entry.viewer.chrome.ui.position.ReaderPageIndicator
import app.katari.entry.viewer.chrome.ui.position.ReaderProgressIndicator
import app.katari.entry.viewer.chrome.ui.position.ReaderUnderPages
import app.katari.presentation.kit.content.ReadingMetrics
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.window.stableNavigationBars
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

internal fun BookReaderProgress?.showsFooter(showsTimeAndBattery: Boolean): Boolean =
    showsTimeAndBattery || this?.usesFooter == true

/**
 * The row at the bottom of the screen that [BookReaderFooter] takes, above the navigation bar, which the row keeps
 * clear of even while the footer shows nothing.
 */
@Composable
internal fun BookReaderFooterRow(
    progress: BookReaderProgress?,
    showsTimeAndBattery: Boolean,
    powerSource: PowerSource,
    clockFormat: SystemClockFormat,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.stableNavigationBars.only(WindowInsetsSides.Bottom)),
        contentAlignment = Alignment.Center,
    ) {
        if (progress.showsFooter(showsTimeAndBattery)) {
            BookReaderFooter(
                progress = progress,
                showsTimeAndBattery = showsTimeAndBattery,
                powerSource = powerSource,
                clockFormat = clockFormat,
                modifier = Modifier.padding(vertical = KatariTheme.spacing.xxs),
            )
        }
    }
}

/**
 * What sits under the page: the progress when it is shown as text, between the time in [clockFormat] and the battery
 * from [powerSource] when [showsTimeAndBattery]. Progress drawn along the page edge leaves the footer to the time and
 * battery. Under a two-page spread each page gets its own number, centred under it. Half-open like a book, a single
 * number or percentage sits under the end half rather than on the crease. The footer keeps clear of a side cutout like
 * the pages do, so its middle lines up with theirs.
 */
@Composable
private fun BookReaderFooter(
    progress: BookReaderProgress?,
    showsTimeAndBattery: Boolean,
    powerSource: PowerSource,
    clockFormat: SystemClockFormat,
    modifier: Modifier = Modifier,
) {
    val footerProgress = progress?.takeIf { it.usesFooter }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
        contentAlignment = Alignment.Center,
    ) {
        if (showsTimeAndBattery) TimeAndBattery(powerSource, clockFormat)
        if (footerProgress != null) {
            val page = footerProgress as? BookReaderProgress.Page
            val facingPage = page?.facingPage
            ReaderUnderPages(
                modifier = Modifier.fillMaxWidth(),
                facing = if (page != null && facingPage != null) {
                    { ReaderPageIndicator(facingPage, page.totalPages, Modifier.align(Alignment.Center)) }
                } else {
                    null
                },
                rightToLeft = page?.rightToLeft == true,
            ) {
                BookReaderFooterProgressIndicator(
                    progress = footerProgress,
                    modifier = Modifier.align(Alignment.Center),
                )
            }
        }
    }
}

/** The time and the battery's charge, at the footer's two ends; the battery shows once its charge is known. */
@Composable
private fun BoxScope.TimeAndBattery(powerSource: PowerSource, clockFormat: SystemClockFormat) {
    val time by rememberDeviceTime(clockFormat)
    val battery by remember(powerSource) { powerSource.batteryPercent() }.collectAsState(null)
    ReaderProgressIndicator(
        text = time,
        modifier = Modifier.align(Alignment.CenterStart).padding(start = ReadingMetrics.blockInset),
    )
    battery?.let { percent ->
        ReaderProgressIndicator(
            text = stringResource(MR.strings.book_reader_footer_battery, percent),
            modifier = Modifier.align(Alignment.CenterEnd).padding(end = ReadingMetrics.blockInset),
        )
    }
}
