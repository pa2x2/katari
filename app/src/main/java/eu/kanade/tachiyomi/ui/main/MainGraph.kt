package eu.kanade.tachiyomi.ui.main

import app.katari.profiles.core.ProfileManager
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.tachiyomi.core.security.SecurityPreferences

interface MainGraph {
    val uiPreferences: UiPreferences
    val securityPreferences: SecurityPreferences
    val profileManager: ProfileManager
}
