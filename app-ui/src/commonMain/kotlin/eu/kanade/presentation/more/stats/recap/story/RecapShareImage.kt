package eu.kanade.presentation.more.stats.recap.story

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import app.katari.presentation.kit.theme.StoryPalette
import eu.kanade.presentation.more.stats.recap.components.LocalRecapCoverLoads
import eu.kanade.presentation.more.stats.recap.components.LocalRecapTitleTargets
import eu.kanade.presentation.more.stats.recap.components.RecapCoverLoads
import eu.kanade.presentation.more.stats.recap.motion.LocalRecapClock
import eu.kanade.presentation.more.stats.recap.motion.RecapClock
import eu.kanade.presentation.more.stats.recap.page.RecapPage
import eu.kanade.tachiyomi.ui.stats.recap.story.StatisticsRecapPage

/**
 * Draws [page] as a 1080 by 1920 image without showing it, and hands it to [onImage]. The image is always the upright
 * page with its entrance over, whatever the window shows. Composed only while a page is being shared.
 */
@Composable
internal fun RecapShareImage(
    page: StatisticsRecapPage,
    palette: StoryPalette,
    periodTitle: String,
    footer: String,
    onImage: suspend (ImageBitmap) -> Unit,
) {
    val layer = rememberGraphicsLayer()
    val loads = remember { RecapCoverLoads() }
    CompositionLocalProvider(
        LocalRecapClock provides RecapClock.Still,
        LocalRecapCoverLoads provides loads,
        LocalRecapTitleTargets provides null,
    ) {
        Box(Modifier.clearAndSetSemantics {}) {
            RecapPage(
                page = page,
                palette = palette,
                periodTitle = periodTitle,
                footer = footer,
                modifier = Modifier.drawWithContent {
                    layer.record {
                        drawRect(palette.background)
                        this@drawWithContent.drawContent()
                    }
                },
            )
        }
    }
    LaunchedEffect(Unit) {
        loads.await()
        // The covers' last change still has to be drawn into the layer.
        repeat(2) { withFrameNanos {} }
        onImage(layer.toImageBitmap())
    }
}
