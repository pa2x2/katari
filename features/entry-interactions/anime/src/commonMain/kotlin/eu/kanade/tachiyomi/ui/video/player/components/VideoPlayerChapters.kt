package eu.kanade.tachiyomi.ui.video.player.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import app.katari.entry.viewer.chrome.ui.pointer.mediaControl
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.KeyboardArrowDown
import app.katari.presentation.kit.content.InlineIcon
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.layout.RowList
import app.katari.presentation.kit.list.SettingsRow
import app.katari.presentation.kit.list.rowGroupItems
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import eu.kanade.tachiyomi.source.entry.PlaybackMarkerKind
import eu.kanade.tachiyomi.ui.video.player.markers.VideoPlayerChapter
import eu.kanade.tachiyomi.ui.video.player.markers.VideoPlayerChapterName
import eu.kanade.tachiyomi.ui.video.player.playback.formatPlaybackTimestamp
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * The name of the part playing, after the time under the timeline. Where there are chapters, tapping it lists them
 * ([onClick]); a part marked to skip in an episode without chapters, such as its credits, has no list to open.
 */
@Composable
internal fun VideoPlayerChapterLabel(
    name: VideoPlayerChapterName,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .mediaControl()
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        onClickLabel = stringResource(MR.strings.anime_chapters_show),
                        role = Role.Button,
                        onClick = onClick,
                    )
                } else {
                    Modifier
                },
            )
            .padding(horizontal = KatariTheme.spacing.s, vertical = KatariTheme.spacing.s),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(KatariTheme.spacing.xxs),
    ) {
        Text(
            text = "· ${name.text()}",
            modifier = Modifier.weight(1f, fill = false),
            role = TextRole.Body,
            tone = ContentTone.OnMedia,
            overflow = TextOverflow.Ellipsis,
            maxLines = 1,
        )
        if (onClick != null) {
            InlineIcon(
                imageVector = MaterialSymbols.Rounded.KeyboardArrowDown,
                contentDescription = null,
                role = TextRole.Body,
                tone = ContentTone.OnMedia,
            )
        }
    }
}

/** The settings' Chapters page: each chapter with where it starts, the playing one filled. */
@Composable
internal fun ColumnScope.VideoPlayerChapterList(
    chapters: List<VideoPlayerChapter>,
    current: VideoPlayerChapter?,
    onSelect: (VideoPlayerChapter) -> Unit,
) {
    RowList(
        modifier = Modifier.fillMaxWidth().weight(1f, fill = false),
        contentPadding = PaddingValues(bottom = KatariTheme.spacing.l),
    ) {
        rowGroupItems(items = chapters, key = { it.startMs }, selected = { it == current }) { chapter ->
            SettingsRow(
                title = chapter.name.text(),
                trailing = {
                    Text(
                        text = formatPlaybackTimestamp(chapter.startMs),
                        role = TextRole.Supporting,
                        tone = ContentTone.Secondary,
                    )
                },
                onClick = { onSelect(chapter) },
            )
        }
    }
}

@Composable
internal fun VideoPlayerChapterName.text(): String = when (this) {
    is VideoPlayerChapterName.Given -> text
    is VideoPlayerChapterName.Numbered -> stringResource(MR.strings.anime_chapter_numbered, number)
    is VideoPlayerChapterName.Marker -> stringResource(
        when (kind) {
            PlaybackMarkerKind.INTRO, PlaybackMarkerKind.MIXED_INTRO -> MR.strings.anime_chapter_intro
            PlaybackMarkerKind.RECAP -> MR.strings.anime_chapter_recap
            PlaybackMarkerKind.OUTRO, PlaybackMarkerKind.MIXED_OUTRO -> MR.strings.anime_chapter_credits
            PlaybackMarkerKind.PREVIEW -> MR.strings.anime_chapter_preview
            PlaybackMarkerKind.CHAPTER -> error("A chapter the source doesn't name is numbered")
        },
    )
}
