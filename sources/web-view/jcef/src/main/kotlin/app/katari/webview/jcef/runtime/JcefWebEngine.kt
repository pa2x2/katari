package app.katari.webview.jcef.runtime

import app.katari.core.platform.network.WebEngine

/** The Chromium JCEF carries, read from the Java runtime without starting it. */
class JcefWebEngine : WebEngine {
    override val chromeMajorVersion: Int? by lazy {
        (JcefPresenceCheck.check() as? JcefPresence.Present)?.chromiumVersion?.substringBefore('.')?.toIntOrNull()
    }
}
