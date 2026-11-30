package app.katari.sync.server.web.page

import app.katari.sync.protocol.backup.AccountBackup
import app.katari.sync.server.web.request.visitor
import io.ktor.server.application.ApplicationCall
import kotlinx.html.h1
import kotlinx.html.p

/** Asks before deleting [backup], naming whose it is, when it was made and its size, since nothing brings it back. */
internal suspend fun ApplicationCall.respondDeleteBackupPage(backup: AccountBackup) {
    val token = visitor.formToken
    respondPage("Delete backup", section = PageSection.MyAccount) {
        centreCard {
            h1 { +"Delete this backup?" }
            p("lede") {
                // An uploaded backup's set already says how it got here
                val whose = if (backup.device == null) backup.setName else "${backup.setName} · ${backup.kindText}"
                +"$whose · "
                backupTime(backup.madeAtMillis)
                +" · ${byteSizeText(backup.size)}. A deleted backup can't be restored."
            }
            postForm(ownBackupDeletionPath(backup.id), token) {
                actions {
                    linkButton("Cancel", ACCOUNT_PATH, ButtonStyle.Text)
                    submitButton("Delete backup", ButtonStyle.DangerFilled)
                }
            }
        }
    }
}
