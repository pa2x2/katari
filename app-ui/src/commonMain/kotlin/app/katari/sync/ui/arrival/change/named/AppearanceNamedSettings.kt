package app.katari.sync.ui.arrival.change.named

import eu.kanade.domain.ui.UiPreferences
import eu.kanade.presentation.more.settings.widget.themeModeLabels
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/** Appearance's settings changed on rows of their own make: the theme's mode. */
internal val appearanceNamedSettings = listOf(
    valueSetting(MR.strings.pref_theme_mode, { UiPreferences(it).themeMode }) {
        stringResource(themeModeLabels.getValue(it))
    },
)
