package eu.kanade.presentation.more.stats.recap.page

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import app.katari.presentation.kit.content.StoryLetterRole
import app.katari.presentation.kit.content.StoryWords
import app.katari.presentation.kit.theme.TextRole
import eu.kanade.presentation.more.stats.recap.components.RecapTypeParts
import eu.kanade.presentation.more.stats.recap.components.recapTypeTitles
import eu.kanade.presentation.more.stats.recap.components.rememberRecapFormats
import eu.kanade.presentation.more.stats.recap.motion.RecapLetters
import eu.kanade.presentation.more.stats.recap.motion.RecapReadingTime
import eu.kanade.presentation.more.stats.recap.motion.RecapText
import eu.kanade.presentation.more.stats.recap.motion.rememberRecapEntrance
import eu.kanade.tachiyomi.source.entry.EntryType
import eu.kanade.tachiyomi.ui.stats.recap.story.StatisticsRecapPage
import tachiyomi.i18n.*
import tachiyomi.i18n.text.joinToNames
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import java.time.YearMonth

/** How the time divided between entry types, as parts of the page itself. */
@Composable
internal fun RecapTypesPage(page: StatisticsRecapPage.Types) {
    RecapPageLayout(
        head = { RecapLetters(stringResource(MR.strings.statistics_recap_types_kicker), StoryLetterRole.Heading) },
        bookPicture = RecapBookPicture.WholePage,
        picture = { RecapTypeParts(page.shares, Modifier.fillMaxSize()) },
        foot = page.ledMonths?.let { (type, months) ->
            { RecapText(ledMonthsText(type, months), role = TextRole.Body) }
        },
    )
}

@Composable
private fun ledMonthsText(type: EntryType, months: List<YearMonth>): String {
    val formats = rememberRecapFormats()
    val titles = recapTypeTitles(type)
    return if (months.size <= MOST_NAMED_MONTHS) {
        stringResource(MR.strings.statistics_recap_types_led, titles, months.map { formats.month(it) }.joinToNames())
    } else {
        pluralStringResource(MR.plurals.statistics_recap_types_led_months, months.size, titles, months.size)
    }
}

/** The period's genres, each name as tall as its share of the time. */
@Composable
internal fun RecapGenresPage(page: StatisticsRecapPage.Genres) {
    val fromStart = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1 else 1
    RecapPageLayout(
        head = { RecapLetters(stringResource(MR.strings.statistics_recap_genres_kicker), StoryLetterRole.Heading) },
        pictureArrangement = Arrangement.Center,
        picture = {
            page.genres.forEach { RecapReadingTime(it.name) }
            StoryWords(
                words = page.genres.map { it.name },
                shares = page.genres.map { it.percent / 100f },
                modifier = Modifier.fillMaxWidth(),
                wordModifier = { index ->
                    val slide by rememberRecapEntrance(SLIDE_MILLIS, index * SLIDE_STEP_MILLIS, SlideEasing)
                    Modifier.graphicsLayer { translationX = fromStart * (slide - 1f) * SLIDE_FROM * size.width }
                },
            )
        },
        foot = {
            RecapText(
                text = stringResource(
                    MR.strings.statistics_recap_genre_titles,
                    page.genres.first().name,
                    page.topGenreTitles,
                    page.topTitleCount,
                ),
                role = TextRole.Body,
            )
        },
    )
}

/** The most months named one by one; more are counted. */
private const val MOST_NAMED_MONTHS = 3
private const val SLIDE_MILLIS = 560
private const val SLIDE_STEP_MILLIS = 110

/** How far to the side a name starts, in its own widths, which takes it past the page's edge. */
private const val SLIDE_FROM = 1.2f
private val SlideEasing = CubicBezierEasing(0.15f, 0.9f, 0.25f, 1f)
