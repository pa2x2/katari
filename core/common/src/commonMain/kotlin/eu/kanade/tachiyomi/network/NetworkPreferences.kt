package eu.kanade.tachiyomi.network

import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore

/**
 * @param chromeMajorVersion the web engine's, which the default user agent names, so a site that checks what the
 * browser can do against the version it claims finds them matching; null where there is no web engine.
 */
class NetworkPreferences(
    preferenceStore: PreferenceStore,
    verboseLoggingDefault: Boolean,
    chromeMajorVersion: Int?,
) {
    constructor(preferenceStore: PreferenceStore, verboseLoggingDefault: Boolean = false) :
        this(preferenceStore, verboseLoggingDefault, chromeMajorVersion = null)

    val redactSensitiveHeaders: Preference<Boolean> = preferenceStore.getBoolean("redact_sensitive_headers", true)

    val verboseLogging: Preference<Boolean> = preferenceStore.getBoolean("verbose_logging", verboseLoggingDefault)

    val dohProvider: Preference<Int> = preferenceStore.getInt("doh_provider", -1)

    val defaultUserAgent: Preference<String> = preferenceStore.getString(
        "default_user_agent",
        "Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) " +
            "Chrome/${maxOf(chromeMajorVersion ?: 0, MINIMUM_CHROME_VERSION)}.0.0.0 Mobile Safari/537.36",
    )

    private companion object {
        // An outdated WebView would name a Chrome old enough for sites to turn away
        const val MINIMUM_CHROME_VERSION = 149
    }
}
