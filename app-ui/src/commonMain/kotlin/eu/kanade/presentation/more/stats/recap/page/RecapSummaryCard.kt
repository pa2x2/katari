package eu.kanade.presentation.more.stats.recap.page

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.katari.presentation.kit.content.StoryLetterRole
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import eu.kanade.presentation.more.stats.recap.StoryMetrics
import eu.kanade.presentation.more.stats.recap.components.RecapFormats
import eu.kanade.presentation.more.stats.recap.components.books.RecapRankedPile
import eu.kanade.presentation.more.stats.recap.components.books.RecapStand
import eu.kanade.presentation.more.stats.recap.components.rememberRecapFormats
import eu.kanade.presentation.more.stats.recap.motion.RecapLetters
import eu.kanade.presentation.more.stats.recap.motion.RecapText
import eu.kanade.tachiyomi.ui.stats.recap.story.StatisticsRecapSummary
import eu.kanade.tachiyomi.ui.stats.recap.story.SummaryFigure
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

/** The card a recap is shared as: the total, the top five as a pile and up to four figures, readable at a glance. */
@Composable
internal fun RecapSummaryCard(summary: StatisticsRecapSummary, periodTitle: String) {
    val isBook = LocalRecapPageForm.current.isBook
    RecapPageLayout(
        head = {
            Column(
                verticalArrangement = if (isBook) Arrangement.spacedBy(KatariTheme.spacing.s) else Arrangement.Top,
            ) {
                RecapLetters(
                    stringResource(MR.strings.statistics_recap_summary_kicker, periodTitle),
                    if (isBook) StoryLetterRole.Heading else StoryLetterRole.Small,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(KatariTheme.spacing.s)) {
                    RecapTotalCountUp(
                        summary.durationMillis,
                        if (isBook) StoryLetterRole.Hero else StoryLetterRole.Figure,
                        Modifier.weight(1f, fill = false).alignByBaseline(),
                    )
                    RecapLetters(
                        recapTotalUnit(summary.durationMillis),
                        StoryLetterRole.Heading,
                        Modifier.alignByBaseline(),
                    )
                }
            }
        },
        bookPicture = RecapBookPicture.Foot,
        gap = StoryMetrics.cardGap,
        picture = {
            if (summary.titles.size > MOST_STANDING) {
                RecapRankedPile(summary.titles, StoryMetrics.rankedBookMinOnCard, Modifier.fillMaxWidth())
            } else {
                RecapStand(summary.titles, Modifier.fillMaxWidth())
            }
        },
        foot = { SummaryFigures(summary.figures, isBook) },
    )
}

/**
 * Two columns of figures. The second is as wide as its widest, so a long genre gets the room beside a short number, or
 * both are [even] where there is room enough.
 */
@Composable
private fun SummaryFigures(figures: List<SummaryFigure>, even: Boolean) {
    val formats = rememberRecapFormats()
    Row(horizontalArrangement = Arrangement.spacedBy(StoryMetrics.pageGap)) {
        val (first, second) = figures.withIndex().partition { it.index % 2 == 0 }
        listOf(
            first to Modifier.weight(1f),
            second to if (even) Modifier.weight(1f) else Modifier.widthIn(max = StoryMetrics.cardFigureMax),
        ).forEach { (column, modifier) ->
            Column(modifier, verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.s)) {
                column.forEach { (_, figure) ->
                    Column {
                        RecapLetters(figureValue(figure, formats), StoryLetterRole.Heading)
                        RecapText(
                            figureLabel(figure),
                            role = TextRole.Supporting,
                            tone = ContentTone.Secondary,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun figureValue(figure: SummaryFigure, formats: RecapFormats): String = when (figure) {
    is SummaryFigure.LongestRun -> pluralStringResource(MR.plurals.day, figure.days, figure.days)
    is SummaryFigure.Finished -> formats.number(figure.count.toLong())
    is SummaryFigure.TopHour -> formats.hour(figure.hour)
    is SummaryFigure.TopGenre -> figure.name
    is SummaryFigure.ActiveDays -> formats.number(figure.days.toLong())
    is SummaryFigure.Consumed -> formats.number(figure.count.count)
}

@Composable
private fun figureLabel(figure: SummaryFigure): String = when (figure) {
    is SummaryFigure.LongestRun -> stringResource(MR.strings.statistics_recap_figure_longest_run)
    is SummaryFigure.Finished -> pluralStringResource(MR.plurals.statistics_recap_finished_titles, figure.count)
    is SummaryFigure.TopHour -> stringResource(MR.strings.statistics_recap_figure_hour)
    is SummaryFigure.TopGenre -> stringResource(MR.strings.statistics_recap_figure_genre)
    is SummaryFigure.ActiveDays -> stringResource(MR.strings.statistics_recap_figure_active_days)
    is SummaryFigure.Consumed -> stringResource(figure.count.unitLabel).lowercase()
}
