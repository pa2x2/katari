package eu.kanade.presentation.more.stats.recap

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.katari.presentation.kit.button.Button
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.mascot.Pon
import app.katari.presentation.kit.mascot.PonFace
import app.katari.presentation.kit.surface.StoryBanner
import app.katari.presentation.kit.theme.TextRole
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * Points to the year recap at the top of Statistics until it's opened, in the colours its pages take by default, with
 * Pon delighted at its start.
 */
@Composable
internal fun StatisticsYearRecapBanner(title: String, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    StoryBanner(
        onClick = onOpen,
        modifier = modifier,
    ) {
        Pon(PonFace.Delighted)
        Column(Modifier.weight(1f)) {
            Text(
                text = stringResource(MR.strings.statistics_recap_banner_title, title),
                role = TextRole.SectionTitle,
            )
            Text(text = stringResource(MR.strings.statistics_recap_banner_text), role = TextRole.Supporting)
        }
        Button(label = stringResource(MR.strings.action_open), onClick = onOpen)
    }
}
