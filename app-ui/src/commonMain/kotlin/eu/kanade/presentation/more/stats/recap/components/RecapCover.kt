package eu.kanade.presentation.more.stats.recap.components

import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import app.katari.entry.ui.cover.EntryCover
import app.katari.presentation.kit.content.CoverFrame
import app.katari.presentation.kit.content.CoverLettering
import eu.kanade.tachiyomi.ui.stats.recap.story.StatisticsRecapTitle

/** A title's cover as recap pages show it: lifted off the page, and holdable to hide the title. */
@Composable
internal fun RecapCover(
    title: StatisticsRecapTitle,
    width: Dp,
    modifier: Modifier = Modifier,
    lettering: CoverLettering = CoverLettering.Initial,
) {
    EntryCover.Book(
        data = title.cover,
        title = title.title,
        lettering = lettering,
        contentDescription = title.title,
        frame = CoverFrame.None,
        modifier = modifier
            .recapTitleTarget(title.entryId)
            .width(width)
            .storyCoverFrame(width),
    )
}
