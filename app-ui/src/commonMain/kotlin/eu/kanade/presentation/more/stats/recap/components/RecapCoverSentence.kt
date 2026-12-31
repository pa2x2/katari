package eu.kanade.presentation.more.stats.recap.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import app.katari.presentation.kit.theme.TextRole
import eu.kanade.presentation.more.stats.recap.StoryMetrics
import eu.kanade.presentation.more.stats.recap.motion.RecapText
import eu.kanade.tachiyomi.ui.stats.recap.story.StatisticsRecapTitle

/** A sentence about [title] beside its cover. */
@Composable
internal fun RecapCoverSentence(
    title: StatisticsRecapTitle,
    text: String,
    modifier: Modifier = Modifier,
    coverWidth: Dp = StoryMetrics.coverMedium,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(StoryMetrics.pageGap),
    ) {
        RecapCover(title, coverWidth)
        RecapText(text, role = TextRole.Body, modifier = Modifier.weight(1f))
    }
}
