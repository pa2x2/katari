package eu.kanade.tachiyomi.ui.video.player.screen

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import app.katari.entry.interactions.runtime.usage.ProvideReadingSessionReport
import app.katari.entry.interactions.source.EntryChildWebViewAction
import app.katari.entry.interactions.source.EntrySignInPage
import app.katari.entry.interactions.source.rememberEntrySignIn
import app.katari.entry.interactions.viewer.single.ViewedSingleTitleRequests
import app.katari.presentation.kit.theme.VideoViewerTheme
import eu.kanade.tachiyomi.ui.video.player.VideoPlayerViewModel
import eu.kanade.tachiyomi.ui.video.player.components.LocalVideoPlayerClipboard
import eu.kanade.tachiyomi.ui.video.player.components.LocalVideoPlayerSignIn

/** The player's content: loading, the watch screen once a stream is ready, or the error that stopped it. */
@Composable
internal fun VideoPlayerScreen(
    viewModel: VideoPlayerViewModel,
    host: VideoPlayerScreenHost,
) {
    val state by viewModel.state.collectAsState()

    LaunchedEffect(Unit) {
        host.onHideSystemUi()
    }
    val resolvedOrientation by host.settings.orientation.state.collectAsState()
    val orientation = host.visit.orientationOverride ?: resolvedOrientation.effectiveValue
    val videoAspectRatio = host.visit.videoAspectRatio
    val isInPictureInPictureMode = host.pictureInPicture.isInPictureInPictureMode
    LaunchedEffect(orientation, videoAspectRatio, isInPictureInPictureMode) {
        // Picture-in-picture windows take the video's shape on their own.
        if (!isInPictureInPictureMode) host.orientation?.request(orientation, videoAspectRatio)
    }
    val signIn = rememberEntrySignIn(
        openWebView = { signIn: EntrySignInPage ->
            host.onOpenWebView(EntryChildWebViewAction.OPEN_IN_WEB_VIEW, signIn.page, signIn.sourceName)
        }.takeIf { EntryChildWebViewAction.OPEN_IN_WEB_VIEW in host.webViewActions },
        onSignedIn = viewModel::retryAfterSignIn,
    )
    VideoViewerTheme {
        CompositionLocalProvider(
            LocalVideoPlayerClipboard provides host.clipboard,
            LocalVideoPlayerSignIn provides signIn,
        ) {
            ProvideReadingSessionReport(viewModel.sessionReport) {
                when (val current = state) {
                    is VideoPlayerViewModel.State.Loading -> VideoPlayerStartupLoading(
                        current = current,
                        viewModel = viewModel,
                        host = host,
                    )
                    is VideoPlayerViewModel.State.Ready -> {
                        VideoPlayerWatchScreen(
                            current = current,
                            viewModel = viewModel,
                            host = host,
                        )
                    }
                    is VideoPlayerViewModel.State.Error -> VideoPlayerStartupProblem(
                        current = current,
                        viewModel = viewModel,
                        host = host,
                    )
                }
                ViewedSingleTitleRequests(viewModel.singleTitle, host.onOpenEntry, host.onOpenRelated)
            }
        }
    }
}
