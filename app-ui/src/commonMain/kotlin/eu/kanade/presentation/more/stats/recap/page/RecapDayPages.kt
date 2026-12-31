package eu.kanade.presentation.more.stats.recap.page

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import app.katari.presentation.kit.content.StoryLetterRole
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import eu.kanade.presentation.more.stats.components.rememberStatisticsDurationFormatter
import eu.kanade.presentation.more.stats.recap.StoryMetrics
import eu.kanade.presentation.more.stats.recap.components.RecapCoverSentence
import eu.kanade.presentation.more.stats.recap.components.RecapFormats
import eu.kanade.presentation.more.stats.recap.components.nameInSentence
import eu.kanade.presentation.more.stats.recap.components.recapItemsText
import eu.kanade.presentation.more.stats.recap.components.rememberRecapFormats
import eu.kanade.presentation.more.stats.recap.components.time.RecapDayTrack
import eu.kanade.presentation.more.stats.recap.components.time.RecapHourClock
import eu.kanade.presentation.more.stats.recap.motion.RecapCountUp
import eu.kanade.presentation.more.stats.recap.motion.RecapLetters
import eu.kanade.presentation.more.stats.recap.motion.RecapText
import eu.kanade.tachiyomi.ui.stats.recap.story.StatisticsRecapPage
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/** The day with the most time, from midnight to midnight with every time the person sat down. */
@Composable
internal fun RecapBiggestDayPage(page: StatisticsRecapPage.BiggestDay) {
    val formats = rememberRecapFormats()
    RecapPageLayout(
        head = { RecapBiggestDayHeading(page, formats) },
        pictureArrangement = Arrangement.Center,
        picture = {
            RecapCountUp(page.durationMillis, rememberStatisticsDurationFormatter(), StoryLetterRole.Figure)
            RecapDayTrack(
                date = page.date,
                sittings = page.sittings,
                hourLabel = formats::hour,
                modifier = Modifier.padding(top = KatariTheme.spacing.xl),
            )
        },
        foot = {
            val text = biggestDayText(page, formats)
            page.title?.let { RecapCoverSentence(it, text) } ?: RecapText(text, role = TextRole.Body)
        },
    )
}

@Composable
internal fun RecapBiggestDayHeading(day: StatisticsRecapPage.BiggestDay, formats: RecapFormats) {
    RecapLetters(
        stringResource(MR.strings.statistics_recap_biggest_day, formats.weekdayDayMonth(day.date)),
        StoryLetterRole.Heading,
    )
}

/** What a biggest day held and when it ran, as one sentence. */
@Composable
internal fun biggestDayText(page: StatisticsRecapPage.BiggestDay, formats: RecapFormats): String {
    val from = formats.time(page.from)
    val to = formats.time(page.to)
    val title = page.title?.nameInSentence()
        ?: return stringResource(MR.strings.statistics_recap_day_hours, from, to)
    return when {
        !page.isMostlyOneTitle -> stringResource(MR.strings.statistics_recap_day_mostly, title, from, to)
        page.items != null ->
            stringResource(MR.strings.statistics_recap_day_items, title, recapItemsText(page.items), from, to)
        else -> stringResource(MR.strings.statistics_recap_day_title, title, from, to)
    }
}

/** The hours of the day the period's time fell in, on a clock as wide as the page. */
@Composable
internal fun RecapHoursPage(page: StatisticsRecapPage.Hours) {
    val formats = rememberRecapFormats()
    RecapPageLayout(
        head = {
            RecapLetters(
                stringResource(MR.strings.statistics_recap_your_hour, formats.hour(page.topHour)),
                StoryLetterRole.Title,
            )
        },
        pictureArrangement = Arrangement.Center,
        pictureAlignment = Alignment.CenterHorizontally,
        picture = {
            RecapHourClock(
                hourlyDurationMillis = page.hourlyDurationMillis,
                topHour = page.topHour,
                hourLabel = formats::hour,
                modifier = Modifier.weight(1f, fill = false).pastMargins().aspectRatio(1f),
            )
        },
        foot = {
            RecapText(
                text = stringResource(
                    MR.strings.statistics_recap_hour_window,
                    page.windowPercent,
                    formats.hour(page.windowStartHour),
                    formats.hour((page.windowStartHour + WINDOW_HOURS) % HOURS_IN_DAY),
                ) + " " +
                    stringResource(MR.strings.statistics_recap_busiest_weekday, formats.weekday(page.busiestWeekday)),
                role = TextRole.Body,
            )
        },
    )
}

/** Lets the clock reach a little into the page's margins on both sides. */
private fun Modifier.pastMargins(): Modifier = layout { measurable, constraints ->
    val outset = StoryMetrics.hourClockOutset.roundToPx()
    val clock = measurable.measure(constraints.copy(minWidth = 0, maxWidth = constraints.maxWidth + 2 * outset))
    val width = clock.width.coerceAtMost(constraints.maxWidth)
    layout(width, clock.height) { clock.place((width - clock.width) / 2, 0) }
}

private const val WINDOW_HOURS = 4
private const val HOURS_IN_DAY = 24
