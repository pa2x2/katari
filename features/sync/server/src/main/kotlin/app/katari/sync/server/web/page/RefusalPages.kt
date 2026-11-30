package app.katari.sync.server.web.page

import app.katari.sync.server.web.request.WebVisitorKey
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import kotlinx.html.h1
import kotlinx.html.p

/** A POST without the visitor's form token: from another site, or a page left open past its session. */
internal suspend fun ApplicationCall.respondFormExpired() {
    respondMessage(
        "Page expired",
        "This page was open too long or came from somewhere else, so nothing was changed. Open it again and retry.",
        HttpStatusCode.Forbidden,
    )
}

internal suspend fun ApplicationCall.respondNotAllowed() {
    respondMessage("Not allowed", "Only the server's admins can do this.", HttpStatusCode.Forbidden)
}

internal suspend fun ApplicationCall.respondNotFound() {
    respondMessage("Not found", "There is nothing here. It may have been removed.", HttpStatusCode.NotFound)
}

internal suspend fun ApplicationCall.respondLastAdmin() {
    respondMessage(
        "The last admin stays",
        "This is the only enabled admin, so it can't be demoted, disabled or deleted. Make another account an admin " +
            "first.",
        HttpStatusCode.Conflict,
    )
}

internal suspend fun ApplicationCall.respondBackupTooLarge(maxBytes: Long) {
    respondMessage(
        "Backup too large",
        "This server takes backups up to ${byteSizeText(maxBytes)}, so nothing was uploaded. Its admin can raise the " +
            "limit with KATARI_SYNC_MAX_BACKUP_BYTES.",
        HttpStatusCode.PayloadTooLarge,
    )
}

internal suspend fun ApplicationCall.respondNoBackupFile() {
    respondMessage("No file", "Choose a backup file to upload, then send it again.", HttpStatusCode.BadRequest)
}

/** A page whose route failed unexpectedly; the server log holds the cause. */
internal suspend fun ApplicationCall.respondServerFailure() {
    respondMessage(
        "Something went wrong",
        "Something went wrong on the server, so nothing was changed. Try again in a moment.",
        HttpStatusCode.InternalServerError,
    )
}

private suspend fun ApplicationCall.respondMessage(title: String, message: String, status: HttpStatusCode) {
    val account = attributes.getOrNull(WebVisitorKey)?.account
    respondPage(title, status) {
        centreCard {
            h1 { +title }
            p("lede") { +message }
            actions {
                when {
                    account == null -> linkButton("Sign in", SIGN_IN_PATH, ButtonStyle.Filled)
                    account.isAdmin -> linkButton("Back to Accounts", "/", ButtonStyle.Filled)
                    else -> linkButton("Back to My account", ACCOUNT_PATH, ButtonStyle.Filled)
                }
            }
        }
    }
}
