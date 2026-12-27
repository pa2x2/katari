package eu.kanade.presentation.more.settings.widget

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.katari.presentation.kit.list.RowGroupHeader
import app.katari.presentation.kit.surface.pulsingHighlight
import eu.kanade.presentation.more.settings.SettingsHighlight
import tachiyomi.core.common.preference.Preference

@Composable
fun PreferenceGroupHeader(
    title: String,
    isProfileSpecific: Boolean = false,
    highlight: SettingsHighlight? = null,
    setting: Preference<*>? = null,
    titleSuffix: (@Composable () -> Unit)? = null,
) {
    RowGroupHeader(
        text = title,
        modifier = Modifier.pulsingHighlight(highlight),
        trailing = titleSuffix ?: settingTitleSuffix(isProfileSpecific),
        setting = setting,
    )
}
