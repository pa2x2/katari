package eu.kanade.presentation.more.settings.widget

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.katari.presentation.kit.control.SegmentedButtons
import app.katari.presentation.kit.list.ControlRow
import eu.kanade.domain.ui.model.ThemeMode
import tachiyomi.core.common.preference.Preference
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

internal val themeModeLabels = mapOf(
    ThemeMode.SYSTEM to MR.strings.theme_system,
    ThemeMode.LIGHT to MR.strings.theme_light,
    ThemeMode.DARK to MR.strings.theme_dark,
)

@Composable
fun AppThemeModePreferenceWidget(
    value: ThemeMode,
    onItemClick: (ThemeMode) -> Unit,
    title: String? = null,
    setting: Preference<*>? = null,
) {
    ControlRow(title = title, setting = setting) {
        SegmentedButtons(
            options = themeModeLabels.keys.toList(),
            selected = value,
            onSelect = onItemClick,
            label = { stringResource(themeModeLabels.getValue(it)) },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
