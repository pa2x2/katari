package eu.kanade.presentation.more.stats.recap.page

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import app.katari.presentation.kit.content.StoryLetterRole
import app.katari.presentation.kit.theme.TextRole
import eu.kanade.presentation.more.stats.components.rememberStatisticsDurationFormatter
import eu.kanade.presentation.more.stats.recap.StoryMetrics
import eu.kanade.presentation.more.stats.recap.components.HOUR_MILLIS
import eu.kanade.presentation.more.stats.recap.components.MINUTE_MILLIS
import eu.kanade.presentation.more.stats.recap.components.RecapComparedColumns
import eu.kanade.presentation.more.stats.recap.components.RecapCoverSentence
import eu.kanade.presentation.more.stats.recap.components.RecapTotal
import eu.kanade.presentation.more.stats.recap.components.books.RecapStand
import eu.kanade.presentation.more.stats.recap.components.nameInSentence
import eu.kanade.presentation.more.stats.recap.components.recapComparedPeriodText
import eu.kanade.presentation.more.stats.recap.components.rememberRecapFormats
import eu.kanade.presentation.more.stats.recap.components.time.RecapTimeFill
import eu.kanade.presentation.more.stats.recap.components.time.RecapYearDays
import eu.kanade.presentation.more.stats.recap.motion.RecapCountUp
import eu.kanade.presentation.more.stats.recap.motion.RecapLetters
import eu.kanade.presentation.more.stats.recap.motion.RecapText
import eu.kanade.presentation.more.stats.recap.motion.rememberRecapCount
import eu.kanade.tachiyomi.ui.stats.recap.story.StatisticsRecapPage
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import kotlin.math.absoluteValue
import kotlin.math.roundToInt

@Composable
internal fun RecapTotalTimePage(page: StatisticsRecapPage.TotalTime, periodTitle: String) {
    val days = (page.durationMillis / DAY_MILLIS).toInt()
    val hours = (page.durationMillis % DAY_MILLIS / HOUR_MILLIS).toInt()
    RecapPageLayout(
        head = { TotalWords(page.durationMillis, periodTitle) },
        picture = { RecapYearDays(page.year, page.durationByDay, Modifier.fillMaxWidth()) },
        foot = if (days > 0) {
            {
                RecapText(
                    text = if (hours > 0) {
                        stringResource(
                            MR.strings.statistics_recap_days_and_hours,
                            pluralStringResource(MR.plurals.day, days, days),
                            pluralStringResource(MR.plurals.statistics_recap_hours, hours, hours),
                        )
                    } else {
                        pluralStringResource(MR.plurals.statistics_recap_full_days, days, days)
                    },
                    role = TextRole.Body,
                )
            }
        } else {
            null
        },
    )
}

/** A month's opening: its total against the month before, and where most of it went. */
@Composable
internal fun RecapMonthTotalPage(page: StatisticsRecapPage.MonthTotal) {
    val formats = rememberRecapFormats()
    val formatDuration = rememberStatisticsDurationFormatter()
    val change = page.previousDurationMillis?.let { previous ->
        val previousMonth = formats.month(page.month.minusMonths(1L))
        val difference = page.durationMillis - previous
        val amount = formatDuration(difference.absoluteValue)
        when {
            difference.absoluteValue < MINUTE_MILLIS -> null
            difference > 0L -> stringResource(MR.strings.statistics_more_than_period, amount, previousMonth)
            else -> stringResource(MR.strings.statistics_less_than_period, amount, previousMonth)
        }
    }
    RecapPageLayout(
        head = { TotalWords(page.durationMillis, formats.month(page.month)) },
        pictureArrangement = Arrangement.Center,
        picture = { RecapTimeFill(page.durationMillis, Modifier.fillMaxWidth()) },
        foot = {
            change?.let { RecapText(it, role = TextRole.Body) }
            page.topTitle?.let {
                RecapCoverSentence(
                    title = it,
                    text = stringResource(MR.strings.statistics_recap_most_of_it, it.nameInSentence()),
                    coverWidth = StoryMetrics.coverSmall,
                )
            }
        },
    )
}

/** "In 2026 you spent" with the total counting up under it. */
@Composable
private fun TotalWords(durationMillis: Long, periodTitle: String) {
    RecapLetters(stringResource(MR.strings.statistics_recap_spent_in, periodTitle), StoryLetterRole.Heading)
    RecapTotalCountUp(durationMillis, StoryLetterRole.Hero)
    RecapLetters(recapTotalUnit(durationMillis), StoryLetterRole.Title)
}

/** A period's [RecapTotal] counting up. */
@Composable
internal fun RecapTotalCountUp(durationMillis: Long, role: StoryLetterRole, modifier: Modifier = Modifier) {
    val formats = rememberRecapFormats()
    val total = RecapTotal(durationMillis)
    // Under a minute there is nothing to count up to, so the bound shows from the start.
    val lessThanMinute = "<\u200A${formats.number(total.value)}"
    RecapCountUp(
        value = total.value,
        format = if (total.underMinute) { _ -> lessThanMinute } else formats::number,
        role = role,
        modifier = modifier,
    )
}

/** What a total counts: "hours", or "minutes" under an hour. */
@Composable
internal fun recapTotalUnit(durationMillis: Long): String {
    val total = RecapTotal(durationMillis)
    return pluralStringResource(
        if (total.inHours) MR.plurals.statistics_recap_hours_unit else MR.plurals.statistics_recap_minutes_unit,
        total.value.toInt(),
    )
}

@Composable
internal fun RecapMonthHighlightsPage(page: StatisticsRecapPage.MonthHighlights) {
    val formats = rememberRecapFormats()
    RecapPageLayout(
        head = { RecapLetters(stringResource(MR.strings.statistics_recap_month_kicker), StoryLetterRole.Heading) },
        bookPicture = RecapBookPicture.Foot,
        picture = { RecapStand(page.titles, Modifier.fillMaxWidth()) },
        foot = {
            RecapBiggestDayHeading(page.biggestDay, formats)
            RecapText(biggestDayText(page.biggestDay, formats), role = TextRole.Body)
        },
    )
}

/** This period against the one before it, as a change or, once it is several times as much, as how many times. */
@Composable
internal fun RecapComparisonPage(page: StatisticsRecapPage.Comparison, periodTitle: String) {
    val formats = rememberRecapFormats()
    val previous = recapComparedPeriodText(page.previous, formats)
    val change = page.changePercent
    val ratio = 1f + change / 100f
    val inTimes = change >= TIMES_FROM_PERCENT
    val count by rememberRecapCount()
    val figure: (Float) -> String = { counted ->
        if (inTimes) {
            formats.number((ratio * counted).roundToInt().toLong())
        } else {
            val sign = if (change > 0) {
                "+\u200A"
            } else if (change < 0) {
                "−\u200A"
            } else {
                ""
            }
            "$sign${formats.number((change.absoluteValue * counted).roundToInt().toLong())}%"
        }
    }
    RecapPageLayout(
        head = {
            RecapLetters(figure(count), StoryLetterRole.Hero, longest = figure(1f))
            RecapLetters(
                text = when {
                    inTimes -> pluralStringResource(
                        MR.plurals.statistics_recap_times_time,
                        ratio.roundToInt(),
                        previous,
                    )
                    change > 0 -> stringResource(MR.strings.statistics_recap_more_time, previous)
                    change < 0 -> stringResource(MR.strings.statistics_recap_less_time, previous)
                    else -> stringResource(MR.strings.statistics_recap_same_time, previous)
                },
                role = StoryLetterRole.Title,
            )
        },
        picture = { RecapComparedColumns(ratio, previousLabel = previous, currentLabel = periodTitle) },
        foot = page.sameTopTitle?.let {
            {
                RecapCoverSentence(
                    title = it,
                    text = stringResource(MR.strings.statistics_recap_same_top, it.nameInSentence()),
                    coverWidth = StoryMetrics.coverSmall,
                )
            }
        },
    )
}

private const val DAY_MILLIS = 24 * HOUR_MILLIS

/** From three times the time before, a percentage no longer says much. */
private const val TIMES_FROM_PERCENT = 200
