package app.katari.sync.server.web.request

import app.katari.sync.server.account.Account
import app.katari.sync.server.update.ServerRelease
import io.ktor.server.application.ApplicationCall
import io.ktor.util.AttributeKey

/** Who is looking at a web page, as [webRequests] found out before any route runs. */
internal class WebVisitor(
    /** Signed in and enabled now; null for anyone else. */
    val account: Account?,
    /** As the browser sent it; without an [account], its session may have ended or be about to be replaced. */
    val sessionToken: String?,
    /** What every form on the page carries, and what a POST from this visitor must carry ([FormTokens]). */
    val formToken: String,
    /** A newer server release to tell an admin about; null for everyone else. */
    val newerServer: ServerRelease? = null,
)

internal val WebVisitorKey = AttributeKey<WebVisitor>("WebVisitor")

internal val ApplicationCall.visitor: WebVisitor
    get() = attributes[WebVisitorKey]
