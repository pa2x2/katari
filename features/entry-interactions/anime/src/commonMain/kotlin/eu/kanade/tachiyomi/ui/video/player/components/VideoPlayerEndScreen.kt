package eu.kanade.tachiyomi.ui.video.player.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.roundedfilled.PlayArrow
import app.katari.presentation.kit.button.Button
import app.katari.presentation.kit.button.ButtonStyle
import app.katari.presentation.kit.content.Icon
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.focus.takesOffer
import app.katari.presentation.kit.progress.CircularProgressIndicator
import app.katari.presentation.kit.surface.SurfaceContainer
import app.katari.presentation.kit.surface.background
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import eu.kanade.tachiyomi.ui.video.player.gesture.VideoPlayerShortcuts
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * Dims the last frame once an episode finishes and offers the next one. With auto-play on, [countdown] fills the ring
 * around Play and [secondsLeft] counts down to the episode starting on its own; with it off both are null and the
 * screen waits for a tap or Enter. [compact] for a picture-in-picture window, which has room for the ring and Cancel
 * but not the episode's name.
 */
@Composable
internal fun VideoPlayerEndScreen(
    visible: Boolean,
    nextEpisodeName: String,
    countdown: Float?,
    secondsLeft: Int?,
    onPlayNext: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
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
                .background(SurfaceContainer.MediaScrim)
                .videoPlayerSafeContentPadding(includeTop = true, includeBottom = true),
            contentAlignment = Alignment.Center,
        ) {
            val spacing = KatariTheme.spacing
            Column(
                modifier = Modifier.padding(horizontal = if (compact) spacing.m else spacing.xxl),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(if (compact) spacing.xs else spacing.m),
            ) {
                Text(
                    text = if (secondsLeft != null) {
                        stringResource(MR.strings.anime_playback_up_next_in, secondsLeft)
                    } else {
                        stringResource(MR.strings.anime_playback_up_next)
                    },
                    role = TextRole.Label,
                    tone = ContentTone.OnMediaVariant,
                )
                Box(contentAlignment = Alignment.Center) {
                    val playNow = stringResource(MR.strings.anime_playback_play_now)
                    VideoPlayerTransportButton(
                        onClick = onPlayNext,
                        contentSize = if (compact) KatariTheme.sizes.icon else KatariTheme.sizes.iconLarge,
                        label = playNow,
                        modifier = Modifier.takesOffer(playNow, onPlayNext),
                        shortcut = VideoPlayerShortcuts.NextEpisode,
                    ) {
                        Icon(
                            imageVector = MaterialSymbols.RoundedFilled.PlayArrow,
                            contentDescription = playNow,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    if (countdown != null) {
                        CircularProgressIndicator(modifier = Modifier.matchParentSize(), progress = { countdown })
                    }
                }
                if (!compact) {
                    Text(
                        text = nextEpisodeName,
                        modifier = Modifier.fillMaxWidth(),
                        role = TextRole.SectionTitle,
                        tone = ContentTone.OnMedia,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Button(
                    label = stringResource(
                        if (countdown !=
                            null
                        ) {
                            MR.strings.action_cancel
                        } else {
                            MR.strings.action_close
                        },
                    ),
                    onClick = onDismiss,
                    style = ButtonStyle.Text,
                )
            }
        }
    }
}
