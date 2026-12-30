package eu.kanade.tachiyomi.ui.video.player.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.PlayArrow
import app.katari.icons.materialsymbols.rounded.SwapHoriz
import app.katari.icons.materialsymbols.rounded.UnfoldMore
import app.katari.presentation.kit.gesture.InputGuide
import app.katari.presentation.kit.gesture.InputGuideHint
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/** A TV remote's keys in the player, as the gesture guide shows the touch gestures. */
@Composable
internal fun VideoPlayerRemoteGuide(
    seekStepSeconds: Int,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    InputGuide(
        hints = listOf(
            InputGuideHint(
                icon = MaterialSymbols.Rounded.SwapHoriz,
                title = stringResource(PlatformStrings.anime_guide_remote_seek, seekStepSeconds),
                details = listOf(stringResource(PlatformStrings.anime_guide_remote_hold_seek)),
            ),
            InputGuideHint(
                icon = MaterialSymbols.Rounded.PlayArrow,
                title = stringResource(PlatformStrings.anime_guide_remote_play),
                details = listOf(stringResource(MR.strings.anime_guide_hold)),
            ),
            InputGuideHint(
                icon = MaterialSymbols.Rounded.UnfoldMore,
                title = stringResource(PlatformStrings.anime_guide_remote_controls),
                details = listOf(stringResource(PlatformStrings.anime_guide_remote_back)),
            ),
        ),
        onDismiss = onDismiss,
        modifier = modifier,
        safeArea = Modifier.videoPlayerSafeContentPadding(includeTop = true, includeBottom = true),
    )
}
