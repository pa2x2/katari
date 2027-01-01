package eu.kanade.presentation.more.stats.recap.page

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import app.katari.presentation.kit.content.StoryLetterRole
import app.katari.presentation.kit.theme.TextRole
import eu.kanade.presentation.more.stats.components.rememberStatisticsDurationFormatter
import eu.kanade.presentation.more.stats.recap.StoryMetrics
import eu.kanade.presentation.more.stats.recap.components.RecapCover
import eu.kanade.presentation.more.stats.recap.components.books.RecapFinishedPile
import eu.kanade.presentation.more.stats.recap.components.books.RecapSlabs
import eu.kanade.presentation.more.stats.recap.components.books.RecapStand
import eu.kanade.presentation.more.stats.recap.components.nameInSentence
import eu.kanade.presentation.more.stats.recap.components.recapConsumedText
import eu.kanade.presentation.more.stats.recap.components.rememberRecapFormats
import eu.kanade.presentation.more.stats.recap.motion.RecapCountUp
import eu.kanade.presentation.more.stats.recap.motion.RecapLetters
import eu.kanade.presentation.more.stats.recap.motion.RecapText
import eu.kanade.presentation.more.stats.recap.motion.recapFallCountMillis
import eu.kanade.presentation.more.stats.recap.motion.recapSet
import eu.kanade.presentation.more.stats.recap.motion.rememberRecapCount
import eu.kanade.tachiyomi.ui.stats.recap.story.StatisticsRecapPage
import tachiyomi.i18n.*
import tachiyomi.i18n.text.joinToNames
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

/** Every finished title as a book: standing while there are few, in a pile, then in several piles without names. */
@Composable
internal fun RecapFinishedPage(page: StatisticsRecapPage.Finished) {
    val formats = rememberRecapFormats()
    val hidden = page.count - page.titles.size
    RecapPageLayout(
        head = {
            RecapCountUp(
                value = page.count.toLong(),
                format = formats::number,
                role = StoryLetterRole.Hero,
                count = rememberRecapCount(recapFallCountMillis(page.count), COUNT_DELAY_MILLIS),
            )
            RecapLetters(
                pluralStringResource(MR.plurals.statistics_recap_finished_titles, page.count),
                StoryLetterRole.Title,
            )
        },
        bookPicture = RecapBookPicture.Foot,
        picture = {
            when {
                page.count <= MOST_STANDING ->
                    RecapStand(page.titles, Modifier.fillMaxWidth(), hidden = hidden, showsTime = false)
                page.count <= MOST_NAMED -> RecapFinishedPile(page.titles, hidden, Modifier.fillMaxWidth())
                else -> RecapSlabs(page.count, page.titles, Modifier.fillMaxSize())
            }
        },
        foot = page.consumed.takeIf { it.isNotEmpty() }?.let { consumed ->
            {
                RecapText(
                    text = stringResource(
                        MR.strings.statistics_recap_along_the_way,
                        consumed.map { recapConsumedText(it) }.joinToNames(),
                    ),
                    role = TextRole.Body,
                )
            }
        },
    )
}

@Composable
internal fun RecapNewTitlesPage(page: StatisticsRecapPage.NewTitles) {
    val formats = rememberRecapFormats()
    val formatDuration = rememberStatisticsDurationFormatter()
    RecapPageLayout(
        head = {
            RecapLetters(stringResource(MR.strings.statistics_recap_new_kicker), StoryLetterRole.Heading)
            RecapCountUp(page.count.toLong(), formats::number, StoryLetterRole.Hero)
            RecapText(pluralStringResource(MR.plurals.statistics_recap_new_titles, page.count), role = TextRole.Body)
        },
        picture = {
            page.standout?.let { standout ->
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(StoryMetrics.pageGap),
                ) {
                    RecapCover(standout, StoryMetrics.coverStandout, Modifier.recapSet())
                    RecapText(
                        text = stringResource(
                            MR.strings.statistics_recap_new_standout,
                            standout.nameInSentence(),
                            formatDuration(standout.durationMillis),
                        ),
                        role = TextRole.Body,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        },
    )
}

/** The most titles that stand on the floor side by side, here and wherever ranked titles are shown. */
internal const val MOST_STANDING = 3

/** The most books in a pile thick enough for a name. */
private const val MOST_NAMED = 18
private const val COUNT_DELAY_MILLIS = 300
