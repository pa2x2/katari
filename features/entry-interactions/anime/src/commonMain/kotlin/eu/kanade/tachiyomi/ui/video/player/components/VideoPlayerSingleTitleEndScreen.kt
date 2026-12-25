package eu.kanade.tachiyomi.ui.video.player.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import app.katari.entry.interactions.viewer.single.ViewedSingleTitle
import app.katari.entry.interactions.viewer.single.ViewedSingleTitleEnd
import app.katari.presentation.kit.surface.ContentOn
import app.katari.presentation.kit.surface.SurfaceContainer
import app.katari.presentation.kit.surface.background
import app.katari.presentation.kit.theme.KatariTheme

/**
 * Covers the last frame once a title that is always one episode finishes with what [ViewedSingleTitleEnd] offers, below
 * the top bar, which reaches [topBarReach] pixels in.
 */
@Composable
internal fun VideoPlayerSingleTitleEndScreen(
    visible: Boolean,
    single: ViewedSingleTitle,
    onWatchAgain: () -> Unit,
    onDismiss: () -> Unit,
    topBarReach: Int,
    modifier: Modifier = Modifier,
) {
    val motion = KatariTheme.motion
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = fadeIn(motion.fade()),
        exit = fadeOut(motion.fade()),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(SurfaceContainer.MediaShade)
                .padding(top = with(LocalDensity.current) { topBarReach.toDp() })
                .videoPlayerSafeContentPadding(includeBottom = true),
            contentAlignment = Alignment.Center,
        ) {
            ContentOn(SurfaceContainer.MediaShade) {
                ViewedSingleTitleEnd(
                    single = single,
                    onAgain = onWatchAgain,
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .padding(KatariTheme.spacing.l),
                    onDismiss = onDismiss,
                )
            }
        }
    }
}
