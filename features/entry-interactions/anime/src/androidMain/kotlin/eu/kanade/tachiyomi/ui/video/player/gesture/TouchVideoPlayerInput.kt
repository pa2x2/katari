package eu.kanade.tachiyomi.ui.video.player.gesture

import android.view.View
import android.view.accessibility.AccessibilityManager
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.video.engine.spi.player.VideoPlayer
import eu.kanade.tachiyomi.ui.video.player.components.VideoPlayerGestureGuide
import eu.kanade.tachiyomi.ui.video.player.surface.VideoSurface
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * Android's touch gestures, set on the video's own view so they reach it before anything drawn over it, and a mouse's
 * moves over it ([videoPlayerMouseHover]).
 */
internal object TouchVideoPlayerInput : VideoPlayerInput {
    override val hovers = false
    override val byRemote = false

    @Composable
    override fun usesScreenReader(): Boolean {
        val manager = LocalContext.current.getSystemService(AccessibilityManager::class.java)
        var exploring by remember(manager) { mutableStateOf(manager.isTouchExplorationEnabled) }
        DisposableEffect(manager) {
            val listener = AccessibilityManager.TouchExplorationStateChangeListener { exploring = it }
            manager.addTouchExplorationStateChangeListener(listener)
            onDispose { manager.removeTouchExplorationStateChangeListener(listener) }
        }
        return exploring
    }

    @Composable
    override fun Picture(player: VideoPlayer, target: VideoPlayerInputTarget, modifier: Modifier) {
        val sideGestureEdgeExclusionPx = with(LocalDensity.current) { KatariTheme.sizes.touchTarget.toPx() }
        val pinchGesture = remember(target) { VideoPlayerPinchGesture(target) }
        Box(modifier = modifier) {
            VideoSurface(
                player = player,
                framing = { target.pictureFraming },
                aspectRatio = { target.videoAspectRatio },
                modifier = Modifier.matchParentSize().videoPlayerMouseHover(target),
                configure = { view ->
                    view.isClickable = true
                    // It does nothing by key, so Tab goes past it to what brings up the controls
                    view.isFocusable = false
                    // A screen reader gets the described picture over it, as it can't act on the view's own gestures
                    view.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
                    view.setVideoPlayerTouchGestures(
                        target = target,
                        pinchGesture = pinchGesture,
                        edgeExclusionPx = sideGestureEdgeExclusionPx,
                    )
                },
            )
            DescribedPicture(target, modifier = Modifier.matchParentSize())
        }
    }

    /** What a screen reader says of the picture and does on it; touches pass through to the picture. */
    @Composable
    private fun DescribedPicture(target: VideoPlayerInputTarget, modifier: Modifier) {
        val playing by remember(target) { derivedStateOf { target.meansToPlay } }
        val state = stringResource(if (playing) MR.strings.anime_playback_playing else MR.strings.paused)
        val action = stringResource(
            if (target.controlsVisible) {
                MR.strings.anime_playback_hide_controls
            } else {
                MR.strings.anime_playback_show_controls
            },
        )
        Box(
            modifier = modifier.semantics {
                contentDescription = target.title
                stateDescription = state
                onClick(label = action) {
                    target.toggleControls()
                    true
                }
            },
        )
    }

    @Composable
    override fun Guide(seekStepSeconds: Int, onDismiss: () -> Unit, modifier: Modifier) {
        VideoPlayerGestureGuide(seekStepSeconds = seekStepSeconds, onDismiss = onDismiss, modifier = modifier)
    }
}
