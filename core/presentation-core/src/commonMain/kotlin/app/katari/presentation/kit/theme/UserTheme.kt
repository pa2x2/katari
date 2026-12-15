package app.katari.presentation.kit.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.domain.ui.model.AppTheme
import tachiyomi.presentation.core.util.collectAsState

/** The theme the user picked in [UiPreferences], with whether it is dark now, as [KatariTheme] applies it. */
internal class UserTheme(
    val appTheme: AppTheme,
    val isAmoled: Boolean,
    val isDark: Boolean,
)

// Followed as the preferences change, the active profile's after a switch too: a screen that outlives the change, such
// as Android's video player, keeps its content and is never recreated.
@Composable
internal fun currentUserTheme(uiPreferences: UiPreferences): UserTheme {
    val appTheme by uiPreferences.appTheme.collectAsState()
    val isAmoled by uiPreferences.themeDarkAmoled.collectAsState()
    return UserTheme(appTheme = appTheme, isAmoled = isAmoled, isDark = isUserThemeDark(uiPreferences))
}

/** Whether the user's theme is dark now, as each platform decides between light and dark. */
@Composable
internal expect fun isUserThemeDark(uiPreferences: UiPreferences): Boolean
