package eu.kanade.presentation.more.settings.widget

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.katari.presentation.kit.list.RowGroupHeader
import app.katari.presentation.kit.surface.pulsingHighlight
import tachiyomi.core.common.preference.Preference

@Composable
fun PreferenceGroupHeader(
    title: String,
    isProfileSpecific: Boolean = false,
    highlighted: Boolean = false,
    setting: Preference<*>? = null,
) {
    RowGroupHeader(
        text = title,
        modifier = Modifier.pulsingHighlight(Unit.takeIf { highlighted }),
        trailing = settingTitleSuffix(isProfileSpecific),
        setting = setting,
    )
}
