package eu.kanade.tachiyomi.ui.video.player.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.katari.entry.interactions.source.EntryChildWebViewResolution
import app.katari.presentation.kit.navigation.ViewerPanelArea
import app.katari.presentation.kit.navigation.ViewerPanelEdge

/** The locked controls: Unlock alone, where Lock sits in the top panel, so nothing else floats over the picture. */
@Composable
internal fun VideoPlayerLockedOverlay(
    onUnlock: () -> Unit,
    showPictureInPictureButton: Boolean,
    childWebView: EntryChildWebViewResolution.Available?,
    modifier: Modifier = Modifier,
) {
    ViewerPanelArea(edge = ViewerPanelEdge.Top, modifier = modifier, media = true) {
        VideoPlayerTopBarRow(horizontalArrangement = Arrangement.End) {
            VideoPlayerTopBarActions(
                locked = true,
                onToggleLock = onUnlock,
                showPictureInPictureButton = showPictureInPictureButton,
                onEnterPictureInPicture = {},
                onOpenSettings = {},
                childWebView = childWebView,
                onChildWebViewAction = { _, _ -> },
            )
        }
    }
}
