package eu.kanade.tachiyomi.ui.video.player.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import app.katari.entry.viewer.chrome.ui.bars.viewerSubtitle
import app.katari.entry.viewer.chrome.ui.pointer.mediaControl
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.automirroredrounded.ArrowBack
import app.katari.presentation.kit.button.ContentButton
import app.katari.presentation.kit.button.IconButton
import app.katari.presentation.kit.button.IconButtonSize
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import tachiyomi.i18n.*
import tachiyomi.i18n.text.joinToLine
import tachiyomi.presentation.core.i18n.stringResource

/** The title and episode a screen of the player names beside its back button, and what pressing the title opens. */
internal class VideoPlayerHeadingContent(
    val videoTitle: String,
    val episodeName: String,
    val onOpenTitle: () -> Unit,
)

/**
 * The heading's second line under [series]: the episode (see [viewerSubtitle], so a film's episode named like it shows
 * its [episodeNumber]), after the merged member it comes from when the title names the series.
 */
@Composable
internal fun videoPlayerEpisodeLine(
    series: String?,
    memberTitle: String?,
    episodeName: String?,
    episodeNumber: String?,
): String {
    val episode = viewerSubtitle(memberTitle ?: series, episodeName, episodeNumber, MR.strings.display_mode_episode)
    return when {
        memberTitle == null -> episode.orEmpty()
        episode.isNullOrEmpty() -> memberTitle
        else -> joinToLine(memberTitle, episode)
    }
}

/** The series and episode as a window's title names them, or the series alone for an episode without a name. */
@Composable
internal fun videoPlayerWindowTitle(
    series: String,
    memberTitle: String?,
    episodeName: String?,
    episodeNumber: String?,
): String {
    val episode = videoPlayerEpisodeLine(series, memberTitle, episodeName, episodeNumber)
    return if (episode.isEmpty()) series else joinToLine(series, episode)
}

/**
 * Back and the title and episode being watched: the start of the top bar, and all of it while an episode loads. A press
 * on the title calls [onOpenTitle], null while it opens nothing.
 */
@Composable
internal fun VideoPlayerHeading(
    videoTitle: String,
    episodeName: String,
    onOpenTitle: (() -> Unit)?,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = KatariTheme.spacing
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        IconButton(
            icon = MaterialSymbols.AutoMirroredRounded.ArrowBack,
            contentDescription = stringResource(MR.strings.action_back),
            onClick = onBack,
            modifier = Modifier.mediaControl(),
            size = IconButtonSize.Large,
            tone = ContentTone.OnMedia,
        )
        Box(modifier = Modifier.weight(1f).padding(end = spacing.xs)) {
            ContentButton(
                onClick = onOpenTitle ?: {},
                modifier = if (onOpenTitle != null) Modifier.mediaControl() else Modifier,
                enabled = onOpenTitle != null,
            ) {
                Column(modifier = Modifier.padding(horizontal = spacing.m, vertical = spacing.xs)) {
                    Text(
                        text = videoTitle,
                        role = TextRole.SectionTitle,
                        tone = ContentTone.OnMedia,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (episodeName.isNotEmpty()) {
                        Text(
                            text = episodeName,
                            role = TextRole.Supporting,
                            tone = ContentTone.OnMediaVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}
