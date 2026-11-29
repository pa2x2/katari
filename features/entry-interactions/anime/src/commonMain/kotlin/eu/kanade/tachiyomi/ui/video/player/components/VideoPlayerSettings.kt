package eu.kanade.tachiyomi.ui.video.player.components

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.katari.presentation.kit.list.SettingOverrides
import app.katari.presentation.kit.sheet.ViewerSettingsPanel
import eu.kanade.tachiyomi.ui.video.player.posture.VideoPlayerPosture
import eu.kanade.tachiyomi.ui.video.player.posture.currentVideoPlayerPosture

@Composable
internal fun VideoPlayerSettings(
    visible: Boolean,
    onDismissRequest: () -> Unit,
    overrides: SettingOverrides? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val posture = currentVideoPlayerPosture()
    // Half-open on a table, the panel opens in the flat half with the controls
    val area = if (posture is VideoPlayerPosture.Tabletop) Modifier.padding(top = posture.controlsTop) else Modifier
    ViewerSettingsPanel(
        visible = visible,
        onDismissRequest = onDismissRequest,
        modifier = area,
        overrides = overrides,
        content = content,
    )
}
