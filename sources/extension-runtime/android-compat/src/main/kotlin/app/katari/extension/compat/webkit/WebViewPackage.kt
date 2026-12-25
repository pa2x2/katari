package app.katari.extension.compat.webkit

import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import app.katari.extension.compat.AndroidCompatEnvironment

/**
 * The package web views come from, under the name of AOSP's own, with the version of the Chromium the host's pages run
 * on; null where the host has no pages, as on an Android device with no web view installed.
 */
internal fun currentWebViewPackage(): PackageInfo? {
    val version = AndroidCompatEnvironment.current().webPages.chromiumVersion ?: return null
    return PackageInfo().apply {
        packageName = WEB_VIEW_PACKAGE
        versionName = version
        applicationInfo = ApplicationInfo().apply {
            packageName = WEB_VIEW_PACKAGE
            nonLocalizedLabel = "Chromium"
        }
    }
}

private const val WEB_VIEW_PACKAGE = "com.android.webview"
