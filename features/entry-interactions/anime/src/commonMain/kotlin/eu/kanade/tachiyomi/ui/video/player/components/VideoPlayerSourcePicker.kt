package eu.kanade.tachiyomi.ui.video.player.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import app.katari.entry.interactions.runtime.usage.WaitsOnUser
import app.katari.presentation.kit.sheet.ViewerSettingsPages
import eu.kanade.tachiyomi.source.entry.PlaybackSelection
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * The settings with only the source rows, for an episode of [title] that isn't playing: one that failed to open, or is
 * still opening. Apply plays it with the drafted selection.
 */
@Composable
internal fun VideoPlayerSourcePicker(
    visible: Boolean,
    title: String?,
    options: VideoSourceOptions,
    onPreview: (PlaybackSelection) -> Unit,
    onApply: (PlaybackSelection) -> Unit,
    onDismissRequest: () -> Unit,
) {
    if (visible) WaitsOnUser()
    VideoPlayerSettings(visible = visible, onDismissRequest = onDismissRequest) {
        var draft by remember(options.active) { mutableStateOf(options.active) }
        val rows = videoSourceRows(options, draft)
        VideoSourcePreviewEffect(options, draft, onPreview)
        ViewerSettingsPages(
            scope = title,
            tabs = listOf(VideoPlayerSettingsTab.Source),
            tabTitle = { stringResource(it.title) },
        ) {
            VideoSourceRowsColumn(
                rows = rows,
                draft = draft,
                options = options,
                onDraft = { draft = it },
                onRetryPreview = { onPreview(draft) },
                onCancel = { draft = options.active },
                onApply = {
                    onApply(draft)
                    onDismissRequest()
                },
            )
        }
    }
}
