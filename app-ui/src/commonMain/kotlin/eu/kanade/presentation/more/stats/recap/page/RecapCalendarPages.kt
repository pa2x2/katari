package eu.kanade.presentation.more.stats.recap.page

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import app.katari.core.platform.currentPlatformContext
import app.katari.presentation.kit.content.CoverLettering
import app.katari.presentation.kit.content.StoryLetterRole
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.TextRole
import eu.kanade.presentation.more.stats.recap.StoryMetrics
import eu.kanade.presentation.more.stats.recap.components.COVER_RATIO
import eu.kanade.presentation.more.stats.recap.components.LocalRecapPalette
import eu.kanade.presentation.more.stats.recap.components.RecapCover
import eu.kanade.presentation.more.stats.recap.components.calendar.RecapRunCalendar
import eu.kanade.presentation.more.stats.recap.components.nameInSentence
import eu.kanade.presentation.more.stats.recap.components.recapDurationText
import eu.kanade.presentation.more.stats.recap.components.rememberRecapFormats
import eu.kanade.presentation.more.stats.recap.components.time.RecapMonthBars
import eu.kanade.presentation.more.stats.recap.motion.RecapCountUp
import eu.kanade.presentation.more.stats.recap.motion.RecapLetters
import eu.kanade.presentation.more.stats.recap.motion.RecapText
import eu.kanade.presentation.more.stats.recap.motion.rememberRecapEntrance
import eu.kanade.tachiyomi.ui.stats.days
import eu.kanade.tachiyomi.ui.stats.recap.story.StatisticsRecapPage
import eu.kanade.tachiyomi.ui.stats.recap.story.StatisticsRecapTitle
import tachiyomi.i18n.*
import tachiyomi.i18n.platform.pluralStringResource
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

/** Every month of the period with the title that led it. */
@Composable
internal fun RecapMonthTitlesPage(page: StatisticsRecapPage.MonthTitles) {
    val formats = rememberRecapFormats()
    val rise by rememberRecapEntrance(MONTHS_RISE_MILLIS)
    RecapPageLayout(
        head = { RecapLetters(stringResource(MR.strings.statistics_recap_months_led), StoryLetterRole.Heading) },
        pictureArrangement = Arrangement.Top,
        pictureAlignment = Alignment.CenterHorizontally,
        picture = {
            Column(
                verticalArrangement = Arrangement.spacedBy(StoryMetrics.monthRowGap),
                modifier = Modifier.widthIn(max = StoryMetrics.monthGridMax).graphicsLayer {
                    alpha = rise
                    translationY = (1f - rise) * StoryMetrics.monthsRise.toPx()
                },
            ) {
                page.months.chunked(MONTH_COLUMNS).forEach { months ->
                    Row(horizontalArrangement = Arrangement.spacedBy(StoryMetrics.monthColumnGap)) {
                        months.forEach { (month, title) ->
                            Column(
                                verticalArrangement = Arrangement.spacedBy(StoryMetrics.monthLabelGap),
                                modifier = Modifier.weight(1f),
                            ) {
                                RecapText(
                                    formats.shortMonth(month),
                                    role = TextRole.Badge,
                                    tone = ContentTone.Secondary,
                                )
                                MonthCover(title)
                            }
                        }
                        repeat(MONTH_COLUMNS - months.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        },
        foot = page.longestHold?.let { hold ->
            {
                RecapText(
                    text = stringResource(
                        MR.strings.statistics_recap_month_hold,
                        hold.title.nameInSentence(),
                        formats.month(hold.from),
                        formats.month(hold.to),
                    ),
                    role = TextRole.Body,
                )
            }
        },
    )
}

@Composable
private fun MonthCover(title: StatisticsRecapTitle?) {
    val width = StoryMetrics.coverMonth
    if (title != null) {
        RecapCover(title, width, lettering = CoverLettering.Title())
    } else {
        Box(
            Modifier
                .width(width)
                .aspectRatio(COVER_RATIO)
                .background(LocalRecapPalette.current.inkFaint, StoryMetrics.coverShape(width)),
        )
    }
}

@Composable
internal fun RecapMonthTimePage(page: StatisticsRecapPage.MonthTime) {
    val formats = rememberRecapFormats()
    RecapPageLayout(
        head = { RecapLetters(stringResource(MR.strings.statistics_recap_months_kicker), StoryLetterRole.Heading) },
        pictureArrangement = Arrangement.Center,
        picture = {
            RecapMonthBars(
                values = page.months.map { it.second },
                labels = page.months.map { formats.narrowMonth(it.first) },
                highlight = page.months.indexOfFirst { it.first == page.biggest },
                height = StoryMetrics.monthBarsHeight,
            )
        },
        foot = {
            RecapLetters(
                stringResource(MR.strings.statistics_recap_biggest_month, formats.month(page.biggest)),
                StoryLetterRole.Title,
            )
            val duration = recapDurationText(page.biggestDurationMillis)
            RecapText(
                text = page.biggestTitle
                    ?.let {
                        stringResource(MR.strings.statistics_recap_biggest_month_text, duration, it.nameInSentence())
                    }
                    ?: "$duration.",
                role = TextRole.Body,
            )
        },
    )
}

@Composable
internal fun RecapLongestRunPage(page: StatisticsRecapPage.LongestRun) {
    val formats = rememberRecapFormats()
    val context = currentPlatformContext()
    RecapPageLayout(
        head = {
            RecapLetters(stringResource(MR.strings.statistics_recap_run_kicker), StoryLetterRole.Heading)
            RecapCountUp(
                value = page.run.days(),
                format = { context.pluralStringResource(MR.plurals.day, it.toInt(), it.toInt()) },
                role = StoryLetterRole.Figure,
            )
        },
        picture = {
            RecapRunCalendar(
                run = page.run,
                activeDates = page.activeDates,
                periodStart = page.periodStart,
                periodEnd = page.periodEnd,
                modifier = Modifier.weight(1f).fillMaxWidth(),
            )
        },
        foot = {
            RecapText(
                text = stringResource(
                    MR.strings.statistics_recap_run_dates,
                    formats.dayMonth(page.run.start),
                    formats.dayMonth(page.run.endInclusive),
                ) + " " + pluralStringResource(
                    MR.plurals.statistics_recap_active_days_text,
                    page.activeDates.size,
                    page.activeDates.size,
                ),
                role = TextRole.Body,
            )
        },
    )
}

private const val MONTH_COLUMNS = 4
private const val MONTHS_RISE_MILLIS = 420
