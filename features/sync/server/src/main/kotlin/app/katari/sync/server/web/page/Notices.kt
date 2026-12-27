package app.katari.sync.server.web.page

import io.ktor.server.application.ApplicationCall
import kotlinx.html.FlowContent
import kotlinx.html.p
import kotlinx.html.role

/**
 * What a page says after an action redirected to it. Only a key travels in the address (`?done=…`), never the text,
 * so nothing a link carries is written into the page.
 */
internal enum class Notice(val key: String, val text: String) {
    AccountDeleted("account-deleted", "Account deleted. Its devices carry on without sync, keeping what they hold."),
    AdminMade("admin-made", "The account is an admin now."),
    AdminRemoved("admin-removed", "The account is no longer an admin."),
    AccountDisabled("disabled", "Account disabled. Its devices pause syncing until you enable it."),
    AccountEnabled("enabled", "Account enabled. Its devices sync again."),
    StorageLimited("storage-limited", "Storage limit saved."),
    StorageUnlimited("storage-unlimited", "The account can store as much as the server has room for."),
    InviteCancelled("invite-cancelled", "Invite cancelled. Its code no longer works."),
    DeviceRemoved("device-removed", "Device removed. It stops syncing and keeps everything it holds."),
    BackupDeleted("backup-deleted", "Backup deleted."),
    BackupUploaded("backup-uploaded", "Backup uploaded. Every device lists it under Restore backup."),
    LocalTitleAdded("title-added", "Title added. Your devices list it in Browse, under Local source."),
    LocalTitleSaved("title-saved", "Changes saved. Each device follows when it next syncs."),
    LocalTitleDeleted("title-deleted", "Title deleted from the server. Each device follows when it next syncs."),
    LocalTitleOfNewerApp(
        "title-of-newer-app",
        "Not deleted. A newer version of Katari changed this title, so update this server first.",
    ),
    PasswordChanged("password-changed", "Password changed. Every other web sign-in has ended."),
    SyncedDataDeleted(
        "synced-data-deleted",
        "Your synced data is deleted from this server and your devices are removed. They keep everything they hold.",
    ),
    OwnAccountDeleted(
        "own-account-deleted",
        "Your account is deleted from this server. Your devices carry on without sync, keeping what they hold.",
    ),
    ;

    fun path(base: String): String = "$base?done=$key"
}

internal fun FlowContent.notice(call: ApplicationCall) {
    val key = call.request.queryParameters["done"] ?: return
    val notice = Notice.entries.firstOrNull { it.key == key } ?: return
    p("notice") {
        role = "status"
        +notice.text
    }
}
