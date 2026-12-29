package app.katari.webview.engine.devtools

import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat

/**
 * One user agent for everything a page runs: its frames, the frames of other sites that run in processes of their own,
 * such as a challenge's, and their workers. JCEF sets a user agent only for the whole of Chromium, and DevTools sets one
 * per [target][PageTargets], which leaves a frame of another site with Chromium's own; a challenge solved there earns a
 * clearance that the app's requests, sent as the page, never get through with, and a site that sees two user agents may
 * ask a person to prove they are one. The user agent goes with the platform and client hints that fit it
 * ([userAgentOverride]).
 *
 * A service worker keeps the user agent Chromium started with, which is why Chromium is started with the app's own.
 *
 * @param engineVersion the full version of the Chromium the page runs on; null where it isn't known.
 */
class PageUserAgent(
    private val targets: PageTargets,
    @Volatile private var userAgent: String,
    private val engineVersion: String?,
) {
    /** Sets the user agent on the page and on every target it starts from now on. */
    suspend fun apply() {
        targets.onStart { target ->
            // Workers have no Emulation domain
            val domain = if (target.isFrame) "Emulation" else "Network"
            target.send("$domain.setUserAgentOverride", userAgentOverride(userAgent, engineVersion))
        }
        if (targets.page.call(PAGE_OVERRIDE, userAgentOverride(userAgent, engineVersion)) == null) {
            logcat(LogPriority.WARN) { "The page's user agent wasn't set" }
        }
    }

    /** Sets [userAgent] on the page and on the targets it starts from now on; those it started keep the one before. */
    fun update(userAgent: String) {
        if (userAgent == this.userAgent) return
        this.userAgent = userAgent
        targets.page.send(PAGE_OVERRIDE, userAgentOverride(userAgent, engineVersion))
    }

    private companion object {
        const val PAGE_OVERRIDE = "Emulation.setUserAgentOverride"
    }
}
