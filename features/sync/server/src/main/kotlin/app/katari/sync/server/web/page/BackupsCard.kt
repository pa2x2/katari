package app.katari.sync.server.web.page

import app.katari.sync.protocol.backup.AccountBackup
import app.katari.sync.protocol.backup.BackupKind
import kotlinx.html.FlowContent
import kotlinx.html.InputType
import kotlinx.html.ThScope
import kotlinx.html.a
import kotlinx.html.div
import kotlinx.html.h2
import kotlinx.html.input
import kotlinx.html.p
import kotlinx.html.span
import kotlinx.html.table
import kotlinx.html.tbody
import kotlinx.html.td
import kotlinx.html.th
import kotlinx.html.thead
import kotlinx.html.tr

/**
 * The backups the account keeps (D015): each device's set, removed devices' included, then the ones uploaded here, each
 * to download or delete, and a form to upload one. Sets follow their newest backup, as the app's Restore lists them.
 */
internal fun FlowContent.backupsCard(backups: List<AccountBackup>, formToken: String, failed: FailedForm?) {
    div("card") {
        h2 { +"Backups" }
        if (backups.isEmpty()) {
            p("sub empty") {
                +"No backups yet. In Katari, turn on Sync server under Settings → Data and storage → Automatic backups."
            }
        } else {
            backupTable(backups, formToken)
        }
        setting("Upload a backup", "A Katari backup file. Every device then lists it under Restore backup.") {
            formError(failed?.takeIf { it.id == UPLOAD_BACKUP_FORM }?.error)
            uploadForm(ACCOUNT_BACKUPS_PATH, formToken, classes = "upload") {
                input(InputType.file, name = BACKUP_FILE_FIELD) {
                    required = true
                    accept = ".tachibk"
                    attributes["aria-label"] = "Backup file"
                }
                submitButton("Upload", ButtonStyle.Filled)
            }
        }
    }
}

private fun FlowContent.backupTable(backups: List<AccountBackup>, formToken: String) {
    // Uploaded backups have no device, and come after every device's
    val sets = backups.groupBy { it.device }.entries.sortedBy { it.key == null }
    table("list backups") {
        thead {
            tr {
                th(ThScope.col) { +"Made" }
                th(ThScope.col) { +"Kind" }
                th(ThScope.col, classes = "num") { +"Size" }
                th(ThScope.col) { span("hidden-label") { +"Download or delete" } }
            }
        }
        tbody {
            sets.forEach { (_, set) ->
                val first = set.first()
                tr("set") {
                    th(ThScope.colGroup) {
                        colSpan = "4"
                        +first.setName
                        if (first.deviceRemoved) span("tag muted") { +"removed" }
                    }
                }
                set.forEach { backup ->
                    tr {
                        td("name") { backupTime(backup.madeAtMillis) }
                        td { +backup.kindText }
                        td("num") { +byteSizeText(backup.size) }
                        td("row-action") {
                            // Without the download attribute, by which a browser that is signed out would save the page
                            // to sign in on; the answer itself says that it is a file to save
                            a(href = ownBackupPath(backup.id), classes = ButtonStyle.Text.classes) { +"Download" }
                            deleteBackupDialog(backup, formToken)
                        }
                    }
                }
            }
        }
    }
}

/** Whose set [this] is in: its device's name as last given, or that the person uploaded it. */
internal val AccountBackup.setName: String
    get() = when {
        device == null -> "Uploaded"
        deviceName.isEmpty() -> "A removed device"
        else -> deviceName
    }

internal val AccountBackup.kindText: String
    get() = when (kind) {
        BackupKind.AUTOMATIC -> "Automatic"
        BackupKind.MANUAL -> "Manual"
        BackupKind.UPLOADED -> "Uploaded"
    }

internal const val BACKUP_FILE_FIELD = "backup"
internal const val UPLOAD_BACKUP_FORM = "upload-backup"
