package app.katari.presentation.kit.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import eu.kanade.domain.ui.UiPreferences

// AppCompat puts the light or dark choice into the configuration, which isSystemInDarkTheme reads.
@Composable
internal actual fun isUserThemeDark(uiPreferences: UiPreferences): Boolean = isSystemInDarkTheme()
