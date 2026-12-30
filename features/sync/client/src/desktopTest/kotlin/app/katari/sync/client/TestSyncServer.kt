package app.katari.sync.client

import app.katari.sync.protocol.device.DeviceDescription
import app.katari.sync.protocol.device.DeviceId
import app.katari.sync.protocol.device.RegisterDeviceRequest
import app.katari.sync.server.SyncServer
import app.katari.sync.server.account.FirstAdminOutcome
import app.katari.sync.server.config.ServerConfig
import app.katari.sync.server.device.RegistrationOutcome
import app.katari.sync.server.retention.DeletionMarkerRetention
import app.katari.sync.server.retention.UnreferencedFileRetention
import java.io.File
import java.net.ServerSocket
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Instant

/**
 * A real sync server in the test's process, over SQLite in [directory], always on one address: restarting it over a
 * copy of its data or over none stands for a server restored from a backup or replaced by a new one.
 */
internal class TestSyncServer(
    private val directory: File,
    private val pageSize: Int = 3,
    private val maxFileBytes: Long? = null,
) : AutoCloseable {
    private val port = ServerSocket(0).use { it.localPort }
    private var data = directory.resolve("server")
    private var server: SyncServer? = null

    val address = "http://127.0.0.1:$port"

    init {
        start()
    }

    /**
     * Creates an account its devices join by link code, and returns its ID. A server's first account is its admin,
     * made with the setup code as a person would make it, since the server asks apps to wait until then.
     */
    fun account(username: String): Long = running().services.let { services ->
        val setupCode = services.firstAdminSetup.setupCode
        if (setupCode == null) {
            services.storage.accounts.create(username, "", false, services.clock.now().toEpochMilliseconds()).id
        } else {
            val created = services.firstAdminSetup.createAdmin(setupCode, username, "a long password", "127.0.0.1")
            (created as FirstAdminOutcome.Created).account.id
        }
    }

    fun linkCode(accountId: Long): String = running().services.devices.issueLinkCode(accountId, issuedBy = null).code

    /** Disables or enables [accountId], as an admin does on the web page. */
    fun setDisabled(accountId: Long, disabled: Boolean) {
        running().services.storage.accounts.setDisabled(accountId, disabled)
    }

    /** Limits what [accountId] can store, as an admin does on the web page; null for no limit. */
    fun limitStorage(accountId: Long, bytes: Long?) {
        running().services.storage.accounts.setStorageLimit(accountId, bytes)
    }

    fun storedBytes(accountId: Long): Long =
        checkNotNull(running().services.storage.accounts.summary(accountId)).storedBytes

    /**
     * Links a device to [accountId] that never syncs, as one on a version from before what a test checks: the account
     * lists it, and it tells nothing.
     */
    fun linkIdleDevice(accountId: Long, name: String): DeviceId {
        val request = RegisterDeviceRequest(DeviceDescription(name, "Android", "1.0.0"), linkCode = linkCode(accountId))
        val outcome = running().services.registration.register(request, "127.0.0.1")
        return (outcome as RegistrationOutcome.Registered).response.device
    }

    /** The names of the files the server stores, which are their contents' hashes. */
    fun storedFiles(): List<String> =
        data.resolve("files").walk().filter { it.isFile }.map { it.name }.sorted().toList()

    /** Removes the files no record lists, as the server does once their day of grace has passed. */
    fun removeUnreferencedFilesAfterGrace() {
        val services = running().services
        val later = object : Clock {
            override fun now(): Instant = Clock.System.now() + UnreferencedFileRetention.GRACE * 2
        }
        for (clock in listOf(Clock.System, later)) {
            val _ = UnreferencedFileRetention(services.storage, services.content, clock).sweep()
        }
    }

    /**
     * Drops the deletion markers every device has pulled past, as the server's retention does [later] than now, when
     * devices silent for longer hold none, and returns the newest sequence dropped so far.
     */
    fun dropPassedDeletionMarkers(accountId: Long, later: Duration = Duration.ZERO): Long {
        val services = running().services
        val clock = object : Clock {
            override fun now(): Instant = services.clock.now() + later
        }
        DeletionMarkerRetention(services.storage, clock).sweep(accountId)
        return services.storage.records.markersDroppedThrough(accountId)
    }

    /** A copy of the server's data as it is now, to [restoreFrom] later. */
    fun backUp(): File {
        stop()
        val copy = directory.resolve("backup-${System.nanoTime()}")
        data.copyRecursively(copy)
        start()
        return copy
    }

    fun restoreFrom(backup: File) {
        stop()
        data.deleteRecursively()
        backup.copyRecursively(data)
        start()
    }

    /** Stops answering at its address, as a server that is down, until [comeBack]. */
    fun goAway() = stop()

    fun comeBack() = start()

    /** A new server with no data under the same address. */
    fun replaceWithEmpty() {
        stop()
        data = directory.resolve("server-${System.nanoTime()}")
        start()
    }

    private fun start() {
        val environment = mapOf(ServerConfig.PULL_PAGE_SIZE to "$pageSize") +
            listOfNotNull(maxFileBytes?.let { ServerConfig.MAX_FILE_BYTES to "$it" })
        val config = ServerConfig.fromEnvironment(environment)
            .copy(dataDirectory = data.toPath(), host = "127.0.0.1", port = port, checkForUpdates = false)
        server = SyncServer(config).also { it.start(wait = false) }
    }

    private fun stop() {
        server?.close()
        server = null
    }

    /** How many chapters each title of the account's local source has. */
    fun localTitleChapters(accountId: Long): List<Int> =
        running().services.localTitles.list(accountId).map { it.chapterCount }

    private fun running() = checkNotNull(server)

    override fun close() = stop()
}
