package app.katari.core.platform.network

import app.katari.core.common.platform.PlatformFacility

/** The Chromium the app's web pages run on: Android's WebView, or the one the desktop's Java runtime carries. */
@PlatformFacility
interface WebEngine {
    /** Its Chrome major version, such as 150; null where there is none or it doesn't tell. */
    val chromeMajorVersion: Int?
}
