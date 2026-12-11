package eu.kanade.tachiyomi.core.security

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.core.common.preference.getEnum

class SecurityPreferences(
    preferenceStore: PreferenceStore,
) {

    val useAuthenticator: Preference<Boolean> = preferenceStore.getBoolean("use_biometric_lock", false)

    /** Minutes away from the app before it locks, or [LOCK_ALWAYS] or [LOCK_NEVER]. */
    val lockAppAfter: Preference<Int> = preferenceStore.getInt("lock_app_after", LOCK_ALWAYS)

    val secureScreen: Preference<SecureScreenMode> = preferenceStore.getEnum(
        "secure_screen_v2",
        SecureScreenMode.INCOGNITO,
    )

    /** Whether screens are kept out of screenshots: always, or while [incognitoMode] is on when the mode asks that. */
    fun screenKeptSecure(incognitoMode: Preference<Boolean>): Flow<Boolean> = combine(
        secureScreen.changes(),
        incognitoMode.changes(),
    ) { mode, incognito ->
        mode == SecureScreenMode.ALWAYS || (mode == SecureScreenMode.INCOGNITO && incognito)
    }

    val hideNotificationContent: Preference<Boolean> = preferenceStore.getBoolean("hide_notification_content", false)

    enum class SecureScreenMode {
        ALWAYS,
        INCOGNITO,
        NEVER,
    }

    companion object {
        const val LOCK_ALWAYS = 0
        const val LOCK_NEVER = -1
    }
}
