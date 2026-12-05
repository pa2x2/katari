package app.katari.android.network

import android.webkit.WebView
import app.katari.core.platform.network.WebEngine
import dev.zacsweers.metro.Inject

@Inject
class AndroidWebEngine : WebEngine {
    override val chromeMajorVersion: Int?
        get() = WebView.getCurrentWebViewPackage()?.versionName?.substringBefore('.')?.toIntOrNull()
}
