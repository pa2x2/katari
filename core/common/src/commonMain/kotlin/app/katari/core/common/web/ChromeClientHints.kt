package app.katari.core.common.web

/**
 * The client hints Chrome sends with a user agent naming it: the `Sec-CH-UA` headers and `navigator.userAgentData`. A
 * web engine spoofing Chrome sends these in place of its own, which name the engine and its version.
 */
class ChromeClientHints(
    val majorVersion: String,
    /** Chrome reduces its user agent to "<major>.0.0.0", but its hints keep the exact version. */
    val fullVersion: String,
    /** In the order Chrome sends them. */
    val brands: List<ChromeBrand>,
)

class ChromeBrand(val brand: String, val majorVersion: String, val fullVersion: String)

/**
 * The hints for [userAgent], or null when it isn't Chrome's. [engineVersion] is the web engine's full version, which is
 * the exact version sent where the engine is the Chrome the user agent names.
 */
fun chromeClientHints(userAgent: String, engineVersion: String?): ChromeClientHints? {
    val match = CHROME_VERSION.find(userAgent) ?: return null
    val major = match.groupValues[1]
    val fullVersion = engineVersion?.takeIf { it.substringBefore('.') == major }
        ?: (major + match.groupValues[2].ifEmpty { ".0.0.0" })
    return ChromeClientHints(major, fullVersion, chromeBrands(major.toInt(), fullVersion))
}

/**
 * Chromium derives the GREASE brand, its version and the order of the brands from the major version
 * (`GenerateBrandVersionList` in components/embedder_support/user_agent_utils.cc), so an engine of another version
 * sends ones no such Chrome sends.
 */
private fun chromeBrands(major: Int, fullVersion: String): List<ChromeBrand> {
    val greaseVersion = GREASED_VERSIONS[major % GREASED_VERSIONS.size]
    val first = GREASEY_CHARS[major % GREASEY_CHARS.size]
    val second = GREASEY_CHARS[(major + 1) % GREASEY_CHARS.size]
    val brands = listOf(
        ChromeBrand("Not${first}A${second}Brand", greaseVersion, "$greaseVersion.0.0.0"),
        ChromeBrand("Chromium", "$major", fullVersion),
        ChromeBrand("Google Chrome", "$major", fullVersion),
    )
    val order = BRAND_ORDERS[major % BRAND_ORDERS.size]
    return List(brands.size) { position -> brands[order.indexOf(position)] }
}

private val CHROME_VERSION = Regex("""Chrome/(\d+)((?:\.\d+)*)""")

private val GREASEY_CHARS = listOf(" ", "(", ":", "-", ".", "/", ")", ";", "=", "?", "_")
private val GREASED_VERSIONS = listOf("8", "99", "24")

// Each gives the positions of the GREASE brand, Chromium and Google Chrome
private val BRAND_ORDERS = listOf(
    listOf(0, 1, 2),
    listOf(0, 2, 1),
    listOf(1, 0, 2),
    listOf(1, 2, 0),
    listOf(2, 0, 1),
    listOf(2, 1, 0),
)
