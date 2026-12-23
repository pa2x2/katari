package eu.kanade.presentation.more.settings.widget

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import app.katari.presentation.kit.list.ThemeChoiceRow
import app.katari.ui.di.LocalAppUiGraph
import eu.kanade.domain.ui.model.AppTheme
import tachiyomi.core.common.preference.Preference

@Composable
fun AppThemePreferenceWidget(
    value: AppTheme,
    amoled: Boolean,
    onItemClick: (AppTheme) -> Unit,
    title: String? = null,
    setting: Preference<*>? = null,
) {
    val themeHost = LocalAppUiGraph.current.appThemeHost
    val appThemes = remember(themeHost) {
        AppTheme.entries
            .filterNot { it.titleRes == null || (it == AppTheme.MONET && !themeHost.isDynamicColorAvailable) }
    }
    ThemeChoiceRow(
        themes = appThemes,
        selected = value,
        amoled = amoled,
        onSelect = onItemClick,
        title = title,
        setting = setting,
    )
}
