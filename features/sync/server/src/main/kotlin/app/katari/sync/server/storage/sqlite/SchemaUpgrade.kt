package app.katari.sync.server.storage.sqlite

import app.cash.sqldelight.TransacterImpl
import app.cash.sqldelight.db.QueryResult
import app.katari.sync.server.storage.DataDirectoryProblem
import io.ktor.util.logging.KtorSimpleLogger
import java.nio.file.Path
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import kotlin.io.path.createDirectories
import kotlin.io.path.deleteIfExists
import kotlin.io.path.getLastModifiedTime
import kotlin.io.path.listDirectoryEntries
import kotlin.time.TimeSource

/**
 * Brings the database [file] to this server's schema and records [serverVersion] as the one that last opened it.
 *
 * Migrations only go forward, so before upgrading a database it saves a copy in `backups/` beside it, which the server
 * that wrote it can open again; going back is stopping the server and putting that copy in place. A database a newer
 * server changed is refused, naming that server. The schema version is SQLite's user_version, as SQLDelight's own
 * drivers keep it.
 */
internal class SchemaUpgrade(
    private val driver: SqliteFileDriver,
    private val file: Path,
    private val serverVersion: String,
) {
    private val log = KtorSimpleLogger("app.katari.sync.server.storage")
    private val schema = SyncServerDatabase.Schema
    private val meta = Server_metaQueries(driver)

    fun run() {
        val found = userVersion()
        refuseNewer(found)
        if (found in 1 until schema.version) backUp(found)
        val started = TimeSource.Monotonic.markNow()
        var upgradedFrom: Long? = null
        object : TransacterImpl(driver) {}.transaction {
            // Read again under the write lock: the recovery command may have upgraded it since.
            val version = userVersion()
            refuseNewer(version)
            when (version) {
                0L -> schema.create(driver)
                schema.version -> Unit
                else -> {
                    log.info("Upgrading the database from schema $version to ${schema.version}")
                    schema.migrate(driver, version, schema.version)
                    upgradedFrom = version
                }
            }
            driver.execute(identifier = null, sql = "PRAGMA user_version = ${schema.version}", parameters = 0)
            meta.put(SERVER_VERSION, serverVersion)
        }
        upgradedFrom?.let { log.info("Upgraded the database in ${started.elapsedNow().inWholeMilliseconds} ms") }
    }

    private fun userVersion(): Long = driver.executeQuery(
        identifier = null,
        sql = "PRAGMA user_version",
        mapper = { cursor ->
            cursor.next()
            QueryResult.Value(cursor.getLong(0) ?: 0L)
        },
        parameters = 0,
    ).value

    // Every schema has had server_meta, but databases older servers wrote don't say which server last opened them.
    private fun lastServerVersion(): String? = meta.valueOf(SERVER_VERSION).executeAsOneOrNull()

    private fun refuseNewer(version: Long) {
        if (version <= schema.version) return
        val writer = lastServerVersion()
        val which = if (writer != null) {
            "was last opened by Katari sync server $writer, which changed it in a way this server, $serverVersion, " +
                "can't read. Run $writer or later"
        } else {
            "was changed by a newer Katari sync server than this one, $serverVersion (database schema $version; this " +
                "server reads up to ${schema.version}). Run that version or later"
        }
        throw DataDirectoryProblem(
            "The database $file $which, or stop the server and put back the copy in ${backups()} that was saved " +
                "before the upgrade.",
        )
    }

    private fun backUp(version: Long) {
        val written = lastServerVersion() ?: "schema-$version"
        val stamp = ZonedDateTime.now(ZoneOffset.UTC).format(STAMP)
        val copy = backups().createDirectories().resolve("$PREFIX$written-$stamp.db")
        try {
            driver.execute(identifier = null, sql = "VACUUM INTO ?", parameters = 1) { bindString(0, copy.toString()) }
        } catch (e: Exception) {
            copy.deleteIfExists()
            throw DataDirectoryProblem(
                "Couldn't save a copy of the database before upgrading it, so it was left as it is: ${e.message}. " +
                    "Make room in ${file.parent} and start the server again.",
                e,
            )
        }
        log.info("Saved a copy of the database as it was before this upgrade at $copy")
        backups().listDirectoryEntries("$PREFIX*.db")
            .sortedByDescending { it.getLastModifiedTime() }
            .drop(KEPT_COPIES)
            .forEach { it.deleteIfExists() }
    }

    private fun backups(): Path = file.resolveSibling("backups")

    private companion object {
        const val SERVER_VERSION = "server_version"
        const val PREFIX = "katari-sync-"

        // Enough to step back over a few upgrades; each is a whole database, which is small beside the files.
        const val KEPT_COPIES = 3
        val STAMP: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'")
    }
}
