package eu.kanade.tachiyomi.ui.security

import app.katari.android.lock.AndroidAppPresence
import app.katari.android.lock.AppLockPrompt
import app.katari.profiles.core.ProfileManager

interface SecurityGraph {
    val profileManager: ProfileManager
    val appLockPrompt: AppLockPrompt
    val androidAppPresence: AndroidAppPresence
}
