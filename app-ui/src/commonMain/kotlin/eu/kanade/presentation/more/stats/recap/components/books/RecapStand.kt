package eu.kanade.presentation.more.stats.recap.components.books

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import app.katari.presentation.kit.content.StoryLetterRole
import app.katari.presentation.kit.layout.BoxWithConstraints
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import eu.kanade.presentation.more.stats.components.rememberStatisticsDurationFormatter
import eu.kanade.presentation.more.stats.recap.StoryMetrics
import eu.kanade.presentation.more.stats.recap.components.COVER_RATIO
import eu.kanade.presentation.more.stats.recap.components.LocalRecapPalette
import eu.kanade.presentation.more.stats.recap.components.RecapCover
import eu.kanade.presentation.more.stats.recap.components.recapTitleTarget
import eu.kanade.presentation.more.stats.recap.components.storyCoverFrame
import eu.kanade.presentation.more.stats.recap.motion.RecapLetters
import eu.kanade.presentation.more.stats.recap.motion.RecapText
import eu.kanade.presentation.more.stats.recap.motion.recapFall
import eu.kanade.tachiyomi.ui.stats.recap.story.StatisticsRecapTitle

/**
 * Up to three titles, too few for a pile, as covers standing on the floor with their names under it.
 *
 * @param hidden how many more stand there blank, for titles that are hidden.
 * @param showsTime whether each has its time under its name.
 */
@Composable
internal fun RecapStand(
    titles: List<StatisticsRecapTitle>,
    modifier: Modifier = Modifier,
    hidden: Int = 0,
    showsTime: Boolean = true,
) {
    val formatDuration = rememberStatisticsDurationFormatter()
    val standing: List<StatisticsRecapTitle?> = titles + List(hidden) { null }
    if (standing.isEmpty()) return
    val widest = StoryMetrics.coversStanding[standing.size - 1]
    val spread = when (standing.size) {
        1 -> Arrangement.Start
        2 -> Arrangement.SpaceAround
        else -> Arrangement.SpaceBetween
    }
    Column(modifier) {
        BoxWithConstraints(Modifier.weight(1f, fill = false)) {
            val width = minOf(widest, maxHeight * COVER_RATIO)
            Row(horizontalArrangement = spread, modifier = Modifier.fillMaxWidth()) {
                standing.forEachIndexed { index, title ->
                    // Every cover keeps the column of its name, however small the room makes it.
                    Box(Modifier.width(widest), contentAlignment = Alignment.BottomCenter) {
                        val fall = Modifier.recapFall(index, standing.size)
                        if (title != null) {
                            RecapCover(title, width, fall)
                        } else {
                            Box(
                                fall.width(width).aspectRatio(COVER_RATIO).storyCoverFrame(width)
                                    .background(LocalRecapPalette.current.inkTrack),
                            )
                        }
                    }
                }
            }
        }
        RecapFloor()
        Row(horizontalArrangement = spread, modifier = Modifier.fillMaxWidth().padding(top = StoryMetrics.bookGap)) {
            standing.forEach { title ->
                Column(
                    verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.xxs),
                    modifier = if (standing.size == 1) Modifier.weight(1f) else Modifier.width(widest),
                ) {
                    if (title == null) return@Column
                    RecapLetters(
                        text = title.title,
                        role = if (standing.size == 1) StoryLetterRole.Title else StoryLetterRole.Small,
                        maxLines = NAME_LINES,
                        modifier = Modifier.recapTitleTarget(title.entryId),
                    )
                    if (showsTime) {
                        RecapText(
                            formatDuration(title.durationMillis),
                            role = TextRole.Supporting,
                            tone = ContentTone.Secondary,
                        )
                    }
                }
            }
        }
    }
}

/** The most lines a name under one of several covers takes; a lone one has room for all of it. */
private const val NAME_LINES = 4
