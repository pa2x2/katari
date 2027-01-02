package app.katari.webview.jcef.runtime

/**
 * Chromium's switches: the JetBrains Runtime's own ([runtimeSwitches], from `JCefAppConfig`) with its scale replaced,
 * the app's, and those of the operating system it runs on ([JcefHost.systemSwitches]). Chromium keeps the last value of
 * a repeated switch, so each switch here appears once.
 */
internal fun chromiumSwitches(runtimeSwitches: List<String>, host: JcefHost) =
    runtimeSwitches.filterNot { it.startsWith(DEVICE_SCALE_FACTOR) } + listOf(
        // The runtime passes AWT's scale, which can be a whole number (1 at 125 %) while the app applies the session's
        // scale itself.
        "$DEVICE_SCALE_FACTOR${host.deviceScaleFactor}",
        // Extensions installed for the system's Chromium, such as a desktop's browser integration, would otherwise load
        // into every page.
        "--disable-extensions",
        // Chrome's components (Widevine, safety lists, on-device models, a speech engine) would otherwise be fetched,
        // about 130 MB, for features web views don't use.
        "--disable-component-update",
    ) + host.systemSwitches

private const val DEVICE_SCALE_FACTOR = "--force-device-scale-factor="
