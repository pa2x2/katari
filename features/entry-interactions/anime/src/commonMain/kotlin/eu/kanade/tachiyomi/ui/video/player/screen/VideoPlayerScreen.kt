package eu.kanade.tachiyomi.ui.video.player.screen

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import app.katari.entry.interactions.runtime.usage.ProvideReadingSessionReport
import app.katari.entry.interactions.viewer.arrival.ChapterDownloadDialog
import app.katari.entry.interactions.viewer.single.ViewedSingleTitleRequests
import app.katari.entry.ui.source.rememberSourceFixer
import app.katari.presentation.kit.theme.VideoViewerTheme
import eu.kanade.tachiyomi.ui.video.player.VideoPlayerViewModel
import eu.kanade.tachiyomi.ui.video.player.components.LocalVideoPlayerClipboard
import eu.kanade.tachiyomi.ui.video.player.components.LocalVideoPlayerSourceFixer
import tachiyomi.i18n.*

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
    VideoViewerTheme {
        CompositionLocalProvider(
            LocalVideoPlayerClipboard provides host.clipboard,
            LocalVideoPlayerSourceFixer provides rememberSourceFixer(viewModel::retryAfterFix),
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
                ChapterDownloadDialog(
                    viewModel.downloadQuestion,
                    MR.strings.download_episode_question,
                    onCancel = {
                        if (state is VideoPlayerViewModel.State.Loading) {
                            host.onClose()
                        } else {
                            viewModel.cancelEpisodeChange()
                        }
                    },
                )
                ViewedSingleTitleRequests(viewModel.singleTitle, host.onOpenEntry, host.onOpenRelated)
            }
        }
    }
}
