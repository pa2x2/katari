package app.katari.presentation.kit.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.domain.ui.model.ThemeMode
import tachiyomi.presentation.core.util.collectAsState as collectPreferenceAsState

// The desktop's own preference decides while the user leaves light or dark to it.
@Composable
internal actual fun isUserThemeDark(uiPreferences: UiPreferences): Boolean {
    val themeMode by uiPreferences.themeMode.collectPreferenceAsState()
    val systemPrefersDark by rememberKatariThemeGraph().systemColorScheme.prefersDark.collectAsState()
    return when (themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> systemPrefersDark
    }
}
