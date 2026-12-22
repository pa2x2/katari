package eu.kanade.presentation.more.stats.recap.page

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import eu.kanade.presentation.more.stats.components.rememberStatisticsDurationFormatter
import eu.kanade.presentation.more.stats.recap.StoryMetrics
import eu.kanade.presentation.more.stats.recap.components.RecapCover
import eu.kanade.presentation.more.stats.recap.components.RecapFormats
import eu.kanade.presentation.more.stats.recap.components.RecapKicker
import eu.kanade.presentation.more.stats.recap.components.RecapText
import eu.kanade.presentation.more.stats.recap.components.recapTitleTarget
import eu.kanade.presentation.more.stats.recap.components.rememberRecapFormats
import eu.kanade.presentation.more.stats.recap.motion.recapReveal
import eu.kanade.tachiyomi.ui.stats.recap.story.StatisticsRecapSummary
import eu.kanade.tachiyomi.ui.stats.recap.story.SummaryFigure
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

/** The card a recap is shared as: the total, the top five and up to four figures, readable at a glance. */
@Composable
internal fun ColumnScope.RecapSummaryCard(summary: StatisticsRecapSummary, periodTitle: String) {
    val formats = rememberRecapFormats()
    val formatDuration = rememberStatisticsDurationFormatter()
    RecapKicker(stringResource(MR.strings.statistics_recap_summary_kicker, periodTitle))
    RecapTotalCountUp(summary.durationMillis, order = 0, compact = true)
    Column(verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.m), modifier = Modifier.recapReveal(1)) {
        summary.titles.forEachIndexed { index, title ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(KatariTheme.spacing.m),
                modifier = Modifier.recapTitleTarget(title.entryId),
            ) {
                RecapText(
                    text = (index + 1).toString(),
                    role = TextRole.SheetTitle,
                    tone = ContentTone.Primary,
                    textAlign = TextAlign.End,
                    modifier = Modifier.width(StoryMetrics.rankWidthSmall),
                )
                RecapCover(title, width = StoryMetrics.coverSmall)
                RecapText(title.title, TextRole.SectionTitle, maxLines = 1, modifier = Modifier.weight(1f))
                RecapText(formatDuration(title.durationMillis), TextRole.Supporting, tone = ContentTone.Secondary)
            }
        }
    }
    Spacer(Modifier.weight(1f))
    // A genre's name can be any length, so it gets a line of its own instead of half of one beside a number
    val (genres, numbers) = summary.figures.partition { it is SummaryFigure.TopGenre }
    val pairs = numbers.chunked(2)
    pairs.forEachIndexed { row, figures ->
        Row(
            horizontalArrangement = Arrangement.spacedBy(KatariTheme.spacing.m),
            modifier = Modifier.recapReveal(row + 2),
        ) {
            figures.forEach { figure -> RecapFigure(figure, formats, Modifier.weight(1f)) }
            if (figures.size == 1) Spacer(Modifier.weight(1f))
        }
    }
    genres.forEach { figure -> RecapFigure(figure, formats, Modifier.recapReveal(pairs.size + 2)) }
}

@Composable
private fun RecapFigure(figure: SummaryFigure, formats: RecapFormats, modifier: Modifier) {
    Column(modifier) {
        RecapText(figureValue(figure, formats), TextRole.SheetTitle, maxLines = 2)
        RecapText(figureLabel(figure), TextRole.Supporting, tone = ContentTone.Secondary, maxLines = 1)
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
    is SummaryFigure.Finished -> stringResource(MR.strings.statistics_recap_figure_finished)
    is SummaryFigure.TopHour -> stringResource(MR.strings.statistics_recap_figure_hour)
    is SummaryFigure.TopGenre -> stringResource(MR.strings.statistics_recap_figure_genre)
    is SummaryFigure.ActiveDays -> stringResource(MR.strings.statistics_recap_figure_active_days)
    is SummaryFigure.Consumed -> stringResource(figure.count.unitLabel).lowercase()
}
