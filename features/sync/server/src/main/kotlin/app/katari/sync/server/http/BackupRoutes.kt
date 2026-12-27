package app.katari.sync.server.http

import app.katari.sync.protocol.backup.AccountBackups
import app.katari.sync.protocol.backup.BackupKind
import app.katari.sync.protocol.http.SyncHttp
import app.katari.sync.server.SyncServices
import app.katari.sync.server.backup.BackupOutcome
import app.katari.sync.server.storage.storage
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.server.http.content.LocalPathContent
import io.ktor.server.plugins.BadRequestException
import io.ktor.server.plugins.NotFoundException
import io.ktor.server.plugins.PayloadTooLargeException
import io.ktor.server.request.contentLength
import io.ktor.server.request.receiveChannel
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.RoutingCall
import io.ktor.server.routing.delete
import io.ktor.server.routing.get
import io.ktor.server.routing.put

internal fun Route.backupRoutes(services: SyncServices) {
    get(SyncHttp.BACKUPS) {
        call.respondProto(AccountBackups(storage { services.backups.list(call.device.accountId) }))
    }
    put(SyncHttp.BACKUPS) {
        val kind = call.query(SyncHttp.BACKUP_KIND) { name ->
            BackupKind.entries.firstOrNull { it.name == name }?.takeIf { it != BackupKind.UPLOADED }
        }
        val madeAt = call.query(SyncHttp.BACKUP_MADE_AT) { it.toLongOrNull()?.takeIf { millis -> millis >= 0 } }
        val profiles = call.query(SyncHttp.BACKUP_PROFILES) { it.toIntOrNull()?.takeIf { count -> count >= 0 } }
        val keep = call.query(SyncHttp.BACKUP_KEEP) { it.toIntOrNull()?.takeIf { count -> count >= 1 } }
        val outcome = services.backups.add(
            accountId = call.device.accountId,
            device = call.device.id,
            kind = kind,
            madeAtMillis = madeAt,
            profiles = profiles,
            keep = keep,
            announcedBytes = call.request.contentLength(),
            bytes = call.receiveChannel(),
        )
        when (outcome) {
            is BackupOutcome.Added -> call.respondProto(outcome.backup)
            BackupOutcome.TooLarge -> throw PayloadTooLargeException(services.config.maxBackupBytes)
            BackupOutcome.CutOff -> throw BadRequestException("The backup was cut off")
            BackupOutcome.StorageFull -> call.respondStorageFull()
        }
    }
    get("${SyncHttp.BACKUPS}/{id}") {
        val id = call.backupId()
        val path = storage { services.backups.download(call.device.accountId, id) } ?: throw NotFoundException()
        call.respond(LocalPathContent(path, ContentType.Application.OctetStream))
    }
    delete("${SyncHttp.BACKUPS}/{id}") {
        val id = call.backupId()
        if (!storage { services.backups.delete(call.device.accountId, id) }) throw NotFoundException()
        call.respond(HttpStatusCode.NoContent)
    }
}

private fun RoutingCall.backupId(): Long = parameters["id"]?.toLongOrNull() ?: throw NotFoundException()

private fun <T : Any> RoutingCall.query(name: String, parse: (String) -> T?): T =
    request.queryParameters[name]?.let(parse) ?: throw BadRequestException("A backup needs a valid $name")
