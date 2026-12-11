package app.katari.profiles.ui.switcher

import dev.zacsweers.metro.Inject
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.domain.ui.model.setAppCompatDelegateThemeMode

/** AppCompat's night mode, which composition does not drive, is set to the theme of the profile switched to. */
@Inject
class AndroidProfileSwitchEffects(private val uiPreferences: UiPreferences) : ProfileSwitchEffects {
    override fun switched() = setAppCompatDelegateThemeMode(uiPreferences.themeMode.get())
}
