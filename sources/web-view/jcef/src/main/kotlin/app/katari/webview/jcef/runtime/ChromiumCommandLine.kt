package app.katari.webview.jcef.runtime

import app.katari.core.common.platform.DesktopOperatingSystem

/**
 * Chromium's switches: the JetBrains Runtime's own ([runtimeSwitches], from `JCefAppConfig`) with its scale replaced,
 * the app's, and those of the operating system it runs on. Chromium keeps the last value of a repeated switch, so
 * each switch here appears once.
 */
internal fun chromiumSwitches(runtimeSwitches: List<String>, deviceScaleFactor: Double) =
    runtimeSwitches.filterNot { it.startsWith(DEVICE_SCALE_FACTOR) } + listOf(
        // The runtime passes AWT's scale, which can be a whole number (1 at 125 %) while the app applies the session's
        // scale itself.
        "$DEVICE_SCALE_FACTOR$deviceScaleFactor",
        // Extensions installed for the system's Chromium, such as a desktop's browser integration, would otherwise load
        // into every page.
        "--disable-extensions",
        // Chrome's components (Widevine, safety lists, on-device models, a speech engine) would otherwise be fetched,
        // about 130 MB, for features web views don't use.
        "--disable-component-update",
    ) + systemSwitches(DesktopOperatingSystem.current())

private fun systemSwitches(operatingSystem: DesktopOperatingSystem): List<String> = when (operatingSystem) {
    DesktopOperatingSystem.LINUX -> listOf(
        // The app's windows go through X11, which Chromium otherwise leaves for native Wayland whenever the session
        // is Wayland.
        "--ozone-platform=x11",
        // Chromium would otherwise encrypt its cookies and passwords with a key kept in the desktop's keyring, which
        // can ask the user to unlock it; the app's own cookie store is the one that counts and keeps no such key.
        "--password-store=basic",
    )
}

private const val DEVICE_SCALE_FACTOR = "--force-device-scale-factor="
