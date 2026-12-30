package app.katari.core.common.web

import okhttp3.HttpUrl

/**
 * The sites whose documents or requests something goes to, as the `allowedOriginRules` of Android's web view name them:
 * `*` for every document, one of no origin among them, or `https://host` and `https://host:port`, whose host may start
 * with `*.` for a site's subdomains.
 */
class WebOriginRules private constructor(rules: Collection<String>) {
    /**
     * The regular expression that an origin these rules name matches whole, written so that Kotlin and a page's scripts
     * read it alike.
     */
    val pattern: String = rules.joinToString("|", prefix = "^(?:", postfix = ")$", transform = ::pattern)

    private val regex = Regex(pattern)

    fun allow(url: HttpUrl): Boolean {
        val port = if (url.port == HttpUrl.defaultPort(url.scheme)) "" else ":${url.port}"
        val host = if (':' in url.host) "[${url.host}]" else url.host
        return regex.matches("${url.scheme}://$host$port")
    }

    companion object {
        val EVERY_SITE = WebOriginRules(listOf("*"))

        /** @throws IllegalArgumentException for a rule that is none of the kinds above, as Android's web view does. */
        fun of(rules: Collection<String>): WebOriginRules = WebOriginRules(rules).let {
            if ("*" in
                rules
            ) {
                EVERY_SITE
            } else {
                it
            }
        }

        private val RULE = Regex("""(https?)://(\*\.)?([^/?#@:*\[\]\s]+|\[[0-9a-f:.]+])(?::(\d{1,5}))?""")

        private fun pattern(rule: String): String {
            if (rule == "*") return ".*"
            val (scheme, wildcard, host, port) = RULE.matchEntire(rule.lowercase())?.destructured
                ?: throw IllegalArgumentException("allowedOriginRules $rule is invalid")
            val escapedHost = host.replace(Regex("""[.\[\]]""")) { "\\${it.value}" }
            val subdomain = if (wildcard.isEmpty()) "" else """[^/:]+\."""
            // An origin leaves its scheme's own port out
            val shownPort = port.takeUnless { it.isEmpty() || it.toInt() == HttpUrl.defaultPort(scheme) }
            return "$scheme://$subdomain$escapedHost${shownPort?.let { ":$it" }.orEmpty()}"
        }
    }
}
