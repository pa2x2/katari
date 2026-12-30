package app.katari.sync.server.storage.sqlite

import app.cash.sqldelight.EnumColumnAdapter
import app.katari.sync.server.ServerVersion
import app.katari.sync.server.account.AccountStore
import app.katari.sync.server.activity.ActivityStore
import app.katari.sync.server.backup.AccountBackupStore
import app.katari.sync.server.device.DeviceStore
import app.katari.sync.server.device.LinkCodeStore
import app.katari.sync.server.file.StoredFileIndex
import app.katari.sync.server.invite.InviteStore
import app.katari.sync.server.message.MessageStore
import app.katari.sync.server.record.RecordStore
import app.katari.sync.server.resetcode.ResetCodeStore
import app.katari.sync.server.storage.ServerStorage
import app.katari.sync.server.storage.StorageSpace
import app.katari.sync.server.websession.WebSessionStore
import java.nio.file.Path
import java.util.UUID

/** Server storage in one SQLite file. */
class SqliteServerStorage private constructor(private val driver: SqliteFileDriver) : ServerStorage {
    private val database = SyncServerDatabase(
        driver,
        record_filesAdapter = Record_files.Adapter(categoryAdapter = EnumColumnAdapter()),
        stored_filesAdapter = Stored_files.Adapter(categoryAdapter = EnumColumnAdapter()),
        devicesAdapter = Devices.Adapter(message_kindsAdapter = MessageKindsAdapter),
        account_eventsAdapter = Account_events.Adapter(eventAdapter = EnumColumnAdapter()),
        backupsAdapter = Backups.Adapter(kindAdapter = EnumColumnAdapter()),
    )

    override val instanceId: String = database.transactionWithResult {
        database.server_metaQueries.insertIfAbsent(INSTANCE_ID, UUID.randomUUID().toString())
        database.server_metaQueries.valueOf(INSTANCE_ID).executeAsOne()
    }

    override val records: RecordStore = SqliteRecordStore(database)
    override val accounts: AccountStore = SqliteAccountStore(database, records)
    override val devices: DeviceStore = SqliteDeviceStore(database)
    override val linkCodes: LinkCodeStore = SqliteLinkCodeStore(database)
    override val files: StoredFileIndex = SqliteStoredFileIndex(database)
    override val invites: InviteStore = SqliteInviteStore(database)
    override val resetCodes: ResetCodeStore = SqliteResetCodeStore(database)
    override val webSessions: WebSessionStore = SqliteWebSessionStore(database)
    override val messages: MessageStore = SqliteMessageStore(database)
    override val activity: ActivityStore = SqliteActivityStore(database)
    override val backups: AccountBackupStore = SqliteAccountBackupStore(database)

    override fun <T> transaction(block: () -> T): T = database.transactionWithResult { block() }

    override fun <T> read(block: () -> T): T = driver.reading { database.transactionWithResult { block() } }

    override fun space(): StorageSpace {
        val pageSize = driver.pragma("page_size")
        return StorageSpace(
            bytes = driver.pragma("page_count") * pageSize,
            freeBytes = driver.pragma("freelist_count") * pageSize,
        )
    }

    override fun compact() = driver.vacuum()

    override fun close() = driver.close()

    companion object {
        private const val INSTANCE_ID = "instance_id"

        /** Opens [file], creating it or bringing it to the current schema first ([SchemaUpgrade]). */
        fun open(file: Path): SqliteServerStorage {
            val driver = SqliteFileDriver(file)
            try {
                SchemaUpgrade(driver, file, ServerVersion.name).run()
            } catch (e: Throwable) {
                driver.close()
                throw e
            }
            return SqliteServerStorage(driver)
        }
    }
}
