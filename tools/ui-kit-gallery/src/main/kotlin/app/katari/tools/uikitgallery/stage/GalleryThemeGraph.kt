package app.katari.tools.uikitgallery.stage

import app.katari.presentation.kit.theme.PlatformKatariThemeGraph
import app.katari.presentation.kit.theme.SystemAccentColor
import app.katari.presentation.kit.theme.SystemColorScheme
import app.katari.presentation.kit.theme.SystemInterfaceFont
import app.katari.presentation.kit.theme.SystemReducedMotion
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.domain.ui.model.ThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import tachiyomi.core.common.preference.InMemoryPreferenceStore

/** What the kit's theme reads of the user's settings and the desktop, answered from [settings]. */
class GalleryThemeGraph(settings: StageSettings) : PlatformKatariThemeGraph {
    override val uiPreferences = UiPreferences(InMemoryPreferenceStore()).apply {
        themeMode.set(if (settings.dark) ThemeMode.DARK else ThemeMode.LIGHT)
        appTheme.set(settings.theme)
        themeDarkAmoled.set(settings.amoled)
    }

    override val systemColorScheme = object : SystemColorScheme {
        override val prefersDark: StateFlow<Boolean> = MutableStateFlow(settings.dark)
    }

    override val systemAccentColor = object : SystemAccentColor {
        override val accentArgb: StateFlow<Long?> = MutableStateFlow(null)
    }

    // Compose's default, so a story looks the same on every developer's machine
    override val systemInterfaceFont = object : SystemInterfaceFont {
        override val familyName: String? = null
    }

    override val systemReducedMotion = object : SystemReducedMotion {
        override val prefersReducedMotion: StateFlow<Boolean> = MutableStateFlow(settings.reducedMotion)
    }
}
