package eu.kanade.presentation.more.settings.screen.security

import app.katari.core.common.platform.OptionalPlatformFacility

/**
 * Keeping the app's windows out of screenshots, screen recordings and the system's list of recent apps, which the
 * platform does itself for each window it opens while
 * [eu.kanade.tachiyomi.core.security.SecurityPreferences.screenKeptSecure] asks for it. Binding this says that it does,
 * and the security settings then offer the choice.
 */
@OptionalPlatformFacility
interface SecureScreen
