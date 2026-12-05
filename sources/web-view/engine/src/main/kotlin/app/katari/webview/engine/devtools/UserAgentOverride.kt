package app.katari.webview.engine.devtools

import app.katari.core.common.web.chromeClientHints
import kotlinx.serialization.json.JsonArrayBuilder
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

/**
 * What DevTools' `setUserAgentOverride` takes to make a target [userAgent] in all a site can ask: the header and
 * `navigator.userAgent`, `navigator.platform`, and for a Chrome user agent the client hints (the `Sec-CH-UA` headers
 * and `navigator.userAgentData`), which Chromium otherwise stops sending once the user agent is overridden. A Chrome
 * that sends no hints, or names one system in its user agent and another in its platform, is what a site takes for a
 * program. [engineVersion] is the full version of the Chromium the page runs on.
 */
internal fun userAgentOverride(userAgent: String, engineVersion: String?): JsonObject = buildJsonObject {
    put("userAgent", userAgent)
    val system = UserAgentSystem.of(userAgent)
    put("platform", system.navigatorPlatform)
    val hints = chromeClientHints(userAgent, engineVersion) ?: return@buildJsonObject
    val isMobile = "Mobile" in userAgent
    putJsonObject("userAgentMetadata") {
        putJsonArray("brands") { hints.brands.forEach { addBrand(it.brand, it.majorVersion) } }
        putJsonArray("fullVersionList") { hints.brands.forEach { addBrand(it.brand, it.fullVersion) } }
        put("fullVersion", hints.fullVersion)
        put("platform", system.hintPlatform)
        put("platformVersion", system.version(userAgent))
        // Chrome on a phone tells neither; its user agent's model is the placeholder every phone sends
        put("architecture", if (isMobile) "" else "x86")
        put("bitness", if (isMobile) "" else "64")
        put("model", "")
        put("mobile", isMobile)
    }
}

private fun JsonArrayBuilder.addBrand(brand: String, version: String) {
    addJsonObject {
        put("brand", brand)
        put("version", version)
    }
}

/** The system a user agent names, as the platform string and the client hints tell it. */
private enum class UserAgentSystem(val marker: String, val navigatorPlatform: String, val hintPlatform: String) {
    ANDROID("Android", "Linux armv81", "Android"),
    WINDOWS("Windows", "Win32", "Windows"),
    MAC("Macintosh", "MacIntel", "macOS"),
    LINUX("Linux", "Linux x86_64", "Linux"),
    ;

    /** The system's version for the hints: Android's from the user agent, and none where Chrome sends a fixed one. */
    fun version(userAgent: String): String = when (this) {
        ANDROID -> ANDROID_VERSION.find(userAgent)?.groupValues?.get(1)?.let { "$it.0.0" }.orEmpty()
        else -> ""
    }

    companion object {
        // Android's user agent names Linux too, so it is looked for first
        fun of(userAgent: String): UserAgentSystem = entries.firstOrNull { it.marker in userAgent } ?: LINUX
    }
}

private val ANDROID_VERSION = Regex("""Android (\d+)""")
