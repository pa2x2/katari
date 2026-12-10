package eu.kanade.tachiyomi.ui.video.player.components

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.katari.entry.viewer.chrome.ui.pointer.mediaControl
import app.katari.entry.viewer.chrome.ui.window.ViewerFullScreenShortcut
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.automirroredroundedfilled.ViewList
import app.katari.icons.materialsymbols.rounded.Fullscreen
import app.katari.icons.materialsymbols.rounded.FullscreenExit
import app.katari.icons.materialsymbols.rounded.MobileRotate
import app.katari.icons.materialsymbols.rounded.Speed
import app.katari.icons.materialsymbols.rounded.Subtitles
import app.katari.icons.materialsymbols.roundedfilled.SkipNext
import app.katari.icons.materialsymbols.roundedfilled.SkipPrevious
import app.katari.presentation.kit.button.IconButton
import app.katari.presentation.kit.button.IconButtonSize
import app.katari.presentation.kit.navigation.MediaToolbar
import app.katari.presentation.kit.navigation.MediaToolbarButton
import app.katari.presentation.kit.navigation.mediaToolbarSlot
import app.katari.presentation.kit.theme.ContentTone
import eu.kanade.tachiyomi.ui.video.player.gesture.VideoPlayerShortcuts
import eu.kanade.tachiyomi.ui.video.player.picture.icon
import eu.kanade.tachiyomi.ui.video.player.picture.label
import tachiyomi.domain.entry.model.PictureFraming
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * The row under the timeline: episode skipping, where playback is (the time and the chapter playing) and the settings
 * people change mid-episode on the left, the episode list on the right. A missing previous or next episode drops its
 * button, both are dimmed while [episodeNavigationEnabled] is false (another episode is opening), and Subtitles shows
 * only when the stream has subtitles to pick from. Rotate is null where the window doesn't turn or ignores the app's
 * orientation, which drops it too. The picture button switches between Fit and Fill, and takes a pinch's zoom back to
 * Fit. [volume] follows it where the controls set the volume, and the full-screen button closes the row where the
 * window has a full screen ([fullScreen] says whether it is in it): both desktop's, which Android's row never shows.
 */
@Composable
internal fun VideoPlayerTimelineToolbar(
    /** The playback time, given the slot it takes. */
    position: @Composable (Modifier) -> Unit,
    /** The chapter playing, given the slot it takes; null without chapters. */
    chapter: (@Composable (Modifier) -> Unit)?,
    hasPreviousEpisode: Boolean,
    hasNextEpisode: Boolean,
    episodeNavigationEnabled: Boolean,
    playbackSpeedLabel: String,
    picture: PictureFraming,
    showSubtitles: Boolean,
    onPreviousEpisode: () -> Unit,
    onNextEpisode: () -> Unit,
    onOpenSpeed: () -> Unit,
    onOpenSubtitles: () -> Unit,
    onRotate: (() -> Unit)?,
    onTogglePicture: () -> Unit,
    onOpenEpisodes: () -> Unit,
    volume: (@Composable () -> Unit)?,
    fullScreen: Boolean?,
    onToggleFullScreen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    MediaToolbar(modifier = modifier) {
        if (hasPreviousEpisode) {
            IconButton(
                icon = MaterialSymbols.RoundedFilled.SkipPrevious,
                contentDescription = stringResource(MR.strings.anime_playback_previous_episode),
                onClick = onPreviousEpisode,
                modifier = Modifier.mediaControl(),
                enabled = episodeNavigationEnabled,
                size = IconButtonSize.Large,
                tone = ContentTone.OnMedia,
                shortcut = VideoPlayerShortcuts.PreviousEpisode,
            )
        }
        if (hasNextEpisode) {
            IconButton(
                icon = MaterialSymbols.RoundedFilled.SkipNext,
                contentDescription = stringResource(MR.strings.anime_playback_next_episode),
                onClick = onNextEpisode,
                modifier = Modifier.mediaControl(),
                enabled = episodeNavigationEnabled,
                size = IconButtonSize.Large,
                tone = ContentTone.OnMedia,
                shortcut = VideoPlayerShortcuts.NextEpisode,
            )
        }
        position(Modifier.mediaToolbarSlot(labelDropOrder = POSITION_DROP_ORDER))
        chapter?.invoke(Modifier.mediaToolbarSlot(fillsLeftover = true))
        MediaToolbarButton(
            icon = MaterialSymbols.Rounded.Speed,
            label = playbackSpeedLabel,
            onClick = onOpenSpeed,
            iconDescription = stringResource(MR.strings.anime_playback_speed),
            modifier = Modifier.mediaToolbarSlot(labelDropOrder = SPEED_LABEL_DROP_ORDER).mediaControl(),
        )
        if (showSubtitles) {
            IconButton(
                icon = MaterialSymbols.Rounded.Subtitles,
                contentDescription = stringResource(MR.strings.anime_playback_subtitles),
                onClick = onOpenSubtitles,
                modifier = Modifier.mediaControl(),
                size = IconButtonSize.Large,
                tone = ContentTone.OnMedia,
            )
        }
        if (onRotate != null) {
            IconButton(
                icon = MaterialSymbols.Rounded.MobileRotate,
                contentDescription = stringResource(MR.strings.anime_playback_rotate),
                onClick = onRotate,
                modifier = Modifier.mediaControl(),
                size = IconButtonSize.Large,
                tone = ContentTone.OnMedia,
            )
        }
        MediaToolbarButton(
            icon = picture.icon,
            label = picture.label(),
            onClick = onTogglePicture,
            iconDescription = stringResource(MR.strings.anime_playback_picture),
            modifier = Modifier.mediaToolbarSlot(labelDropOrder = PICTURE_LABEL_DROP_ORDER).mediaControl(),
        )
        volume?.invoke()
        MediaToolbarButton(
            icon = MaterialSymbols.AutoMirroredRoundedFilled.ViewList,
            label = stringResource(MR.strings.episodes),
            onClick = onOpenEpisodes,
            iconDescription = stringResource(MR.strings.action_view_episodes),
            modifier = Modifier
                .mediaToolbarSlot(trailing = true, labelDropOrder = EPISODES_LABEL_DROP_ORDER)
                .mediaControl(),
        )
        if (fullScreen != null) {
            Box(modifier = Modifier.mediaToolbarSlot(trailing = true)) {
                IconButton(
                    icon = if (fullScreen) {
                        MaterialSymbols.Rounded.FullscreenExit
                    } else {
                        MaterialSymbols.Rounded.Fullscreen
                    },
                    contentDescription = stringResource(
                        if (fullScreen) {
                            MR.strings.action_exit_full_screen
                        } else {
                            MR.strings.action_enter_full_screen
                        },
                    ),
                    onClick = onToggleFullScreen,
                    modifier = Modifier.mediaControl(),
                    size = IconButtonSize.Large,
                    tone = ContentTone.OnMedia,
                    shortcut = ViewerFullScreenShortcut,
                )
            }
        }
    }
}

// When the row is short of room, the chapter name goes first (it only takes leftover room), then the episode list's
// label, the picture's and the speed's, and then the time shortens to the position alone.
private const val EPISODES_LABEL_DROP_ORDER = 0
private const val PICTURE_LABEL_DROP_ORDER = 1
private const val SPEED_LABEL_DROP_ORDER = 2
private const val POSITION_DROP_ORDER = 3
