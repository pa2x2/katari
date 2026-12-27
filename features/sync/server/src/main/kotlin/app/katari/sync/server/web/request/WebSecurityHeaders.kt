package app.katari.sync.server.web.request

import io.ktor.http.HttpHeaders
import io.ktor.server.application.ApplicationCall

/**
 * Headers every web page carries. The pages load nothing but the server's own stylesheet, script, font and logo, so
 * the content policy allows nothing else, and no other site may frame them. Pages can show a one-time password or
 * code, so nothing may cache them or send their address on. A route that needs another content policy or caching sets
 * its own, which stands.
 */
internal object WebSecurityHeaders {
    private const val CONTENT_SECURITY_POLICY = "Content-Security-Policy"

    /** Applied as the answer is sent, when its route has had its say. */
    fun apply(call: ApplicationCall) {
        with(call.response.headers) {
            if (get(CONTENT_SECURITY_POLICY) == null) append(CONTENT_SECURITY_POLICY, contentPolicy())
            if (get(HttpHeaders.CacheControl) == null) append(HttpHeaders.CacheControl, "no-store")
            append("Referrer-Policy", "no-referrer")
            append("X-Content-Type-Options", "nosniff")
            append("X-Frame-Options", "DENY")
        }
    }

    /** Lets the page's script send requests to this server and show pictures the person picked before they are sent. */
    fun allowScriptedUploads(call: ApplicationCall) {
        call.response.headers.append(
            CONTENT_SECURITY_POLICY,
            contentPolicy(connections = "'self'", pictures = "'self' blob:"),
        )
    }

    private fun contentPolicy(connections: String = "'none'", pictures: String = "'self'") =
        "default-src 'none'; style-src 'self'; script-src 'self'; font-src 'self'; img-src $pictures; " +
            "connect-src $connections; form-action 'self'; frame-ancestors 'none'; base-uri 'none'"
}
