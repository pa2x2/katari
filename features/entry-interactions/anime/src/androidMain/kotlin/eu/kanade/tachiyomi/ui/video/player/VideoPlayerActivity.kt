package eu.kanade.tachiyomi.ui.video.player

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.viewModels
import androidx.core.graphics.drawable.toDrawable
import app.katari.core.metro.metroGraph
import app.katari.entry.interactions.media.session.ViewerScreenNames
import app.katari.entry.interactions.player.AnimePlayer
import app.katari.entry.interactions.player.AnimePlayerRequest
import app.katari.entry.interactions.viewer.window.ViewerActivity
import app.katari.telemetry.NamedScreen
import dev.zacsweers.metrox.viewmodel.ViewModelGraph

/** Android's window for the anime player ([AnimePlayer]). */
internal class VideoPlayerActivity : ViewerActivity(), NamedScreen {
    override val shownScreenName get() = ViewerScreenNames.ANIME_PLAYER

    /** The player's own, which knows the episode it has gone on to. */
    private val viewModel by viewModels<VideoPlayerViewModel> { metroGraph<ViewModelGraph>().metroViewModelFactory }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The app's theme brings a background of its own, which would show around the video as the window turns
        window.setBackgroundDrawable(Color.BLACK.toDrawable())
        val entryId = intent.getLongExtra(EXTRA_VIDEO_ID, INVALID_ID)
        val episodeId = intent.getLongExtra(EXTRA_EPISODE_ID, INVALID_ID)
        if (entryId == INVALID_ID || episodeId == INVALID_ID) {
            finish()
            return
        }
        val request = AnimePlayerRequest(
            entryId = entryId,
            episodeId = episodeId,
            ownerEntryId = intent.getLongExtra(EXTRA_OWNER_VIDEO_ID, entryId),
            bypassMerge = intent.getBooleanExtra(EXTRA_BYPASS_MERGE, false),
            startPositionMs = intent.getLongExtra(EXTRA_START_POSITION_MS, 0L)
                .takeIf { intent.hasExtra(EXTRA_START_POSITION_MS) },
        )
        val player = metroGraph<AnimePlayerGraph>().animePlayer
        setViewerContent { navigation, window -> player.Content(request, navigation, window, stage = null) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        // The one player is asked to open every episode, also while it plays another one in picture-in-picture. An
        // intent without an episode, such as the media notification's, only brings it forward.
        val opensAnother = intent.hasExtra(EXTRA_EPISODE_ID) &&
            (
                intent.getLongExtra(EXTRA_EPISODE_ID, INVALID_ID) != viewModel.chapterId ||
                    intent.hasExtra(EXTRA_START_POSITION_MS)
                )
        if (opensAnother) {
            finish()
            startActivity(Intent(intent))
        }
    }

    companion object {
        private const val EXTRA_VIDEO_ID = "video_id"
        private const val EXTRA_OWNER_VIDEO_ID = "owner_video_id"
        private const val EXTRA_EPISODE_ID = "episode_id"
        private const val EXTRA_BYPASS_MERGE = "bypass_merge"
        private const val EXTRA_START_POSITION_MS = "start_position_ms"
        private const val INVALID_ID = -1L

        fun newIntent(context: Context, request: AnimePlayerRequest): Intent =
            Intent(context, VideoPlayerActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
                putExtra(EXTRA_VIDEO_ID, request.entryId)
                putExtra(EXTRA_OWNER_VIDEO_ID, request.ownerEntryId)
                putExtra(EXTRA_EPISODE_ID, request.episodeId)
                putExtra(EXTRA_BYPASS_MERGE, request.bypassMerge)
                request.startPositionMs?.let { putExtra(EXTRA_START_POSITION_MS, it) }
            }
    }
}
