package eu.kanade.presentation.more.stats.recap.page

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import app.katari.platform.presentation.platformPresentation
import app.katari.presentation.kit.content.StoryLetterRole
import app.katari.presentation.kit.content.StoryLetters
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import eu.kanade.presentation.more.stats.components.rememberStatisticsDurationFormatter
import eu.kanade.presentation.more.stats.recap.StoryMetrics
import eu.kanade.presentation.more.stats.recap.components.RecapRoomyCover
import eu.kanade.presentation.more.stats.recap.components.RecapSettlingCover
import eu.kanade.presentation.more.stats.recap.components.books.RecapRankedPile
import eu.kanade.presentation.more.stats.recap.components.recapConsumedText
import eu.kanade.presentation.more.stats.recap.components.recapItemsText
import eu.kanade.presentation.more.stats.recap.components.rememberRecapFormats
import eu.kanade.presentation.more.stats.recap.motion.RecapLetters
import eu.kanade.presentation.more.stats.recap.motion.RecapText
import eu.kanade.presentation.more.stats.recap.motion.recapLand
import eu.kanade.presentation.more.stats.recap.motion.recapPulse
import eu.kanade.presentation.more.stats.recap.motion.rememberRecapEntrance
import eu.kanade.tachiyomi.ui.stats.recap.story.StatisticsRecapPage
import eu.kanade.tachiyomi.ui.stats.recap.story.TopTitleMoment
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import java.time.LocalDate

/** The year in large type under the period's covers, which drift behind it as a wall. */
@Composable
internal fun RecapOpeningPage(page: StatisticsRecapPage.Opening) {
    RecapPageLayout(
        behind = { RecapCoverWall(page.covers) },
        picture = {},
        foot = {
            RecapLetters(stringResource(MR.strings.statistics_recap_year_title), StoryLetterRole.Heading)
            RecapLetters(page.year.toString(), StoryLetterRole.Hero)
            RecapText(
                text = stringResource(platformPresentation.pointer.recapStartLabel),
                role = TextRole.Body,
                modifier = Modifier.recapPulse(),
            )
        },
    )
}

/** The title with the most time, its cover landing in front of a one as tall as the page allows. */
@Composable
internal fun RecapTopTitlePage(page: StatisticsRecapPage.TopTitle) {
    val formatDuration = rememberStatisticsDurationFormatter()
    val formats = rememberRecapFormats()
    RecapPageLayout(
        behind = { GiantOne() },
        head = { RecapLetters(stringResource(MR.strings.statistics_recap_top_kicker), StoryLetterRole.Heading) },
        pictureArrangement = Arrangement.Center,
        pictureAlignment = Alignment.End,
        picture = {
            RecapRoomyCover(page.title, StoryMetrics.coverTop, Modifier.weight(1f, fill = false), Modifier.recapLand())
        },
        foot = {
            RecapLetters(page.title.title, StoryLetterRole.Title)
            val time = formatDuration(page.title.durationMillis)
            val figures = page.consumed
                ?.let { stringResource(MR.strings.list_pair, time, recapConsumedText(it)) }
                ?: time
            RecapText("$figures. ${topTitleMomentText(page.moment, formats::dayMonth)}", role = TextRole.Body)
        },
    )
}

@Composable
private fun BoxScope.GiantOne() {
    val rise by rememberRecapEntrance(ONE_MILLIS, ONE_DELAY_MILLIS, OneEasing)
    // Beside the cover, however much wider than it the page is
    val beside = LocalRecapPageForm.current.sideMargin - StoryMetrics.pageSideMargin
    StoryLetters(
        text = "1",
        role = StoryLetterRole.Backdrop,
        tone = ContentTone.Primary,
        modifier = Modifier
            .padding(horizontal = beside)
            .align(BiasAlignment(horizontalBias = -0.85f, verticalBias = -0.4f))
            .graphicsLayer {
                translationY = (1f - rise) * ONE_RISE * size.height
                alpha = ONE_ALPHA
            },
    )
}

@Composable
internal fun RecapTopFivePage(page: StatisticsRecapPage.TopFive) {
    RecapPageLayout(
        head = { RecapLetters(stringResource(MR.strings.statistics_recap_top_five), StoryLetterRole.Heading) },
        bookPicture = RecapBookPicture.Foot,
        picture = { RecapRankedPile(page.titles, thinnest = StoryMetrics.rankedBookMin, Modifier.fillMaxWidth()) },
        foot = {
            RecapText(
                stringResource(MR.strings.statistics_recap_top_five_share, page.sharePercent),
                role = TextRole.Body,
            )
        },
    )
}

/** The first or last title of the period, at the moment it was opened. */
@Composable
internal fun RecapBookendPage(page: StatisticsRecapPage.Bookend) {
    val formats = rememberRecapFormats()
    val time = formats.time(page.at.toLocalTime())
    RecapPageLayout(
        pictureArrangement = Arrangement.Top,
        pictureAlignment = when {
            LocalRecapPageForm.current.isBook -> Alignment.CenterHorizontally
            page.isFirst -> Alignment.Start
            else -> Alignment.End
        },
        picture = { RecapSettlingCover(page.title, StoryMetrics.coverBookend) },
        foot = {
            Column(verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.xs)) {
                RecapLetters(
                    text = stringResource(
                        if (page.isFirst) {
                            MR.strings.statistics_recap_started_with
                        } else {
                            MR.strings.statistics_recap_ended_with
                        },
                    ),
                    role = StoryLetterRole.Heading,
                    tone = ContentTone.Primary,
                )
                RecapLetters(page.title.title, StoryLetterRole.Title)
            }
            val moment =
                page.item?.let { stringResource(MR.strings.statistics_recap_item_at, recapItemsText(it), time) }
                    ?: stringResource(MR.strings.statistics_recap_at, time)
            // Russian and others write weekdays in lowercase
            val day = formats.weekdayDayMonth(page.at).replaceFirstChar { it.titlecase(formats.locale) }
            RecapText("$day. $moment", role = TextRole.Body)
        },
    )
}

@Composable
private fun topTitleMomentText(moment: TopTitleMoment, formatDate: (LocalDate) -> String): String {
    val started = moment.startedOn
    val finished = moment.finishedOn
    return when {
        started != null && finished != null -> stringResource(
            MR.strings.statistics_recap_started_finished,
            formatDate(started),
            formatDate(finished),
        )
        started != null -> pluralStringResource(
            MR.plurals.statistics_recap_started_days_with,
            moment.activeDays,
            moment.activeDays,
            formatDate(started),
        )
        finished != null -> stringResource(MR.strings.statistics_recap_finished_on, formatDate(finished))
        else -> pluralStringResource(MR.plurals.statistics_recap_days_with, moment.activeDays, moment.activeDays)
    }
}

private const val ONE_MILLIS = 900
private const val ONE_DELAY_MILLIS = 300
private const val ONE_RISE = 1.1f

/** Faint enough to stay behind the cover and the words over it. */
private const val ONE_ALPHA = 0.38f
private val OneEasing = CubicBezierEasing(0.2f, 1.2f, 0.3f, 1f)
