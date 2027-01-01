package app.katari.sync.client

import app.katari.core.common.platform.ThisDevice
import app.katari.core.platform.network.NetworkConnectivity
import app.katari.core.platform.network.NetworkState
import app.katari.domain.device.DeviceName
import app.katari.localtitle.LocalTitleKey
import app.katari.profiles.core.ProfileDatabase
import app.katari.sync.client.account.AccountCall
import app.katari.sync.client.account.AfterJoin
import app.katari.sync.client.account.DeviceDirectory
import app.katari.sync.client.account.DeviceListChanges
import app.katari.sync.client.account.DeviceListFollowing
import app.katari.sync.client.account.Disconnection
import app.katari.sync.client.account.JoinResult
import app.katari.sync.client.account.SyncAccount
import app.katari.sync.client.arrival.SettingArrivals
import app.katari.sync.client.capture.SyncCapture
import app.katari.sync.client.connection.AccountServer
import app.katari.sync.client.connection.DeviceNaming
import app.katari.sync.client.connection.DeviceTokenStore
import app.katari.sync.client.connection.SyncConnection
import app.katari.sync.client.downloadrequest.DownloadRequestInbox
import app.katari.sync.client.downloadrequest.DownloadRequestResult
import app.katari.sync.client.downloadrequest.DownloadRequestRetry
import app.katari.sync.client.downloadrequest.DownloadRequestSending
import app.katari.sync.client.downloadrequest.ReceivedDownloadRequest
import app.katari.sync.client.extension.OtherDeviceExtensions
import app.katari.sync.client.file.local.HeldFiles
import app.katari.sync.client.file.transfer.FileDownloads
import app.katari.sync.client.file.transfer.FilePlacement
import app.katari.sync.client.file.transfer.FileTransferRule
import app.katari.sync.client.file.transfer.FileUploads
import app.katari.sync.client.file.transfer.PendingFiles
import app.katari.sync.client.firstsync.ExistingFiles
import app.katari.sync.client.firstsync.ExistingRows
import app.katari.sync.client.firstsync.ExistingSettings
import app.katari.sync.client.firstsync.FirstSyncSteps
import app.katari.sync.client.handoff.EntryHandOff
import app.katari.sync.client.handoff.LastReadDevices
import app.katari.sync.client.identity.SyncedEntries
import app.katari.sync.client.libraryupdate.OtherDeviceLibraryUpdates
import app.katari.sync.client.localsource.LocalLibraryTitles
import app.katari.sync.client.localsource.LocalTitleChoices
import app.katari.sync.client.localsource.LocalTitleDeletion
import app.katari.sync.client.localsource.LocalTitleLibrary
import app.katari.sync.client.localsource.LocalTitleUpkeep
import app.katari.sync.client.localsource.check.LocalFileRecords
import app.katari.sync.client.localsource.check.LocalTitleCheck
import app.katari.sync.client.localsource.check.LocalTitleInsides
import app.katari.sync.client.localsource.download.LocalFileDeletions
import app.katari.sync.client.localsource.download.LocalFileDownloads
import app.katari.sync.client.localsource.download.LocalFileLocks
import app.katari.sync.client.localsource.download.LocalFileParts
import app.katari.sync.client.localsource.download.LocalFileRemoval
import app.katari.sync.client.localsource.download.LocalFileUpdates
import app.katari.sync.client.localsource.file.LocalFileContents
import app.katari.sync.client.localsource.holding.LocalTitleHoldings
import app.katari.sync.client.localsource.keep.KeptTitlesJoining
import app.katari.sync.client.localsource.keep.LocalTitleKeeping
import app.katari.sync.client.localsource.news.LocalTitleNews
import app.katari.sync.client.localsource.request.LocalLibraryRequests
import app.katari.sync.client.localsource.row.LocalTitleRows
import app.katari.sync.client.localsource.send.LocalSendingProgress
import app.katari.sync.client.localsource.send.LocalTitleSending
import app.katari.sync.client.localsource.send.LocalTitleUploads
import app.katari.sync.client.localsource.title.LocalFilePictures
import app.katari.sync.client.localsource.title.SyncedLocalTitles
import app.katari.sync.client.message.DeviceMessaging
import app.katari.sync.client.message.MessageHandler
import app.katari.sync.client.message.MessageHandlers
import app.katari.sync.client.message.MessageInbox
import app.katari.sync.client.message.MessageOutbox
import app.katari.sync.client.outbox.ClockCorrection
import app.katari.sync.client.part.ChoiceFollowing
import app.katari.sync.client.part.DeviceChoices
import app.katari.sync.client.part.ProfileArrivals
import app.katari.sync.client.part.SyncChoiceChanges
import app.katari.sync.client.record.ChangeTransferRule
import app.katari.sync.client.record.UngroupedRecords
import app.katari.sync.client.restore.RestoreStamping
import app.katari.sync.client.resync.FullResync
import app.katari.sync.client.run.PullChanges
import app.katari.sync.client.run.PushChanges
import app.katari.sync.client.run.ServerContinuity
import app.katari.sync.client.run.SyncOutcome
import app.katari.sync.client.run.SyncPass
import app.katari.sync.client.run.SyncRuns
import app.katari.sync.client.run.SyncSteps
import app.katari.sync.client.server.SyncServerClient
import app.katari.sync.client.server.SyncServerClients
import app.katari.sync.client.status.SyncStatusFlow
import app.katari.sync.client.trigger.LiveUpdates
import app.katari.sync.client.trigger.LocalChanges
import app.katari.sync.client.trigger.SyncBackgroundWork
import app.katari.sync.client.trigger.SyncTriggers
import app.katari.sync.protocol.device.DeviceId
import app.katari.sync.protocol.message.DeviceMessage
import app.katari.sync.protocol.message.MessageBody
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import tachiyomi.domain.backup.service.BackupPreferences
import tachiyomi.source.local.server.LocalTitlePlaces
import java.io.File
import java.io.IOException
import java.util.Collections
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours

/**
 * A [SyncTestDevice] with sync's transport wired as the app wires it, talking to a real server over [http]: a test
 * passes a client of its own to cut calls short where a real network would.
 */
internal class SyncingTestDevice(
    file: File,
    http: OkHttpClient = OkHttpClient(),
    private val tokens: MemoryTokens = MemoryTokens(),
) : AutoCloseable {
    val local = SyncTestDevice(file)
    val network = Network()
    val work = RecordedBackgroundWork()
    val clients = SyncServerClients { http }
    private val thisDevice = object : ThisDevice {
        override fun platformName() = file.nameWithoutExtension

        override val platform = "Linux"

        override val appVersion get() = local.appVersion

        override val machineId = file.nameWithoutExtension
    }
    val connection = SyncConnection(local.handler, tokens, thisDevice)
    private val capture = SyncCapture(local.handler, local.settingsCapture, local.fileCapture)
    val directory = DeviceDirectory(local.handler)
    val deviceChoices = DeviceChoices(local.handler, local.writing, local.syncPreferences, directory)
    val handOff = EntryHandOff(local.handler, local.incoming, local.preferences.reads, local.syncPreferences, directory)
    private val heldFiles = HeldFiles(local.handler, local.ownedFiles, local.files.directories)
    private val disconnection = Disconnection(capture, connection, handOff, directory, clients, heldFiles)
    val lastReadDevices = LastReadDevices(local.handler, connection, directory)
    val otherDeviceLibraryUpdates = OtherDeviceLibraryUpdates(local.handler, connection, directory)
    private val resync = FullResync(local.handler, local.writing)
    private val existingRows = ExistingRows(local.driver, local.handler, local.drain)
    private val firstSync = FirstSyncSteps(
        local.firstSync,
        connection,
        existingRows,
        ExistingFiles(local.handler, local.ownedFiles, local.syncPreferences),
        ExistingSettings(local.handler, local.preferences.reads, local.drain),
        resync,
        backupBeforeChange = { true },
    )
    val preferences = local.syncPreferences
    private val continuity = ServerContinuity(local.handler, connection)
    private val fileRule = FileTransferRule(network, preferences)
    private val changeRule = ChangeTransferRule(network, preferences)
    private val uploads = FileUploads(local.handler, local.ownedFiles, heldFiles, fileRule, preferences)

    /** The text of each note another device sent here, as its handler took it. */
    val notes: MutableList<String> = Collections.synchronizedList(mutableListOf())

    /** The download requests other devices sent here, as this device carried them out once their entry was here. */
    val downloadRequests: MutableList<ReceivedDownloadRequest> = Collections.synchronizedList(mutableListOf())
    val syncedEntries = SyncedEntries(local.handler)
    val downloadRequestInbox = DownloadRequestInbox(local.handler, connection, syncedEntries, directory) { request ->
        downloadRequests += request
        DownloadRequestResult.DONE
    }
    private val messageHandlers = MessageHandlers(
        lazyOf(
            setOf(
                downloadRequestInbox,
                object : MessageHandler {
                    override val kind = NOTE

                    override val version = 1

                    override suspend fun handle(message: DeviceMessage) {
                        notes += message.body.payload.decodeToString()
                    }
                },
            ),
        ),
    )
    val naming = DeviceNaming(thisDevice, DeviceName(local.preferences.profiles, thisDevice), messageHandlers)
    val steps = SyncSteps()
    private val messageOutbox = MessageOutbox(local.handler)

    private val messageInbox = MessageInbox(connection, messageHandlers)
    val profileArrivals = ProfileArrivals(local.handler, preferences, local.writing)
    private val choiceFollowing = ChoiceFollowing(preferences, local.writing, local.fileCapture)
    val runs = SyncRuns(
        SyncPass(
            connection, clients, network, preferences, firstSync, resync,
            PullChanges(connection, continuity, local.incoming, handOff, naming, directory),
            PushChanges(
                connection,
                continuity,
                local.pending,
                uploads,
                local.incoming,
            ),
            local.incoming, local.removals, local.pending, local.settingsCapture,
            local.fileCapture, local.drain,
            LocalTitleRows(local.handler, local.writing, connection, preferences, local.preferences.reads),
            uploads,
            FilePlacement(
                local.handler,
                local.ownedFiles,
                heldFiles,
                fileRule,
                FileDownloads(local.files.directories),
                preferences,
            ),
            handOff,
            disconnection,
            steps,
            UngroupedRecords(local.handler),
            messageOutbox,
            messageInbox,
            changeRule,
            fileRule,
            deviceChoices,
            profileArrivals,
            choiceFollowing,
            local.moves,
            directory,
            local.rollback,
            ClockCorrection(local.handler, local.writing),
            lazyOf(setOf(DownloadRequestRetry(downloadRequestInbox))),
        ),
        steps,
    )
    val otherDeviceExtensions = OtherDeviceExtensions(
        local.handler,
        connection,
        directory,
        deviceChoices,
        preferences,
        local.writing,
        runs,
    )
    val restoreStamping = RestoreStamping(
        local.handler,
        local.writing,
        local.settingsCapture,
        local.preferences.reads,
        runs,
        local.drain,
        local.rollback,
    )
    val messaging = DeviceMessaging(connection, messageOutbox, runs)
    val downloadRequestSending = DownloadRequestSending(messaging, syncedEntries)
    val choiceChanges = SyncChoiceChanges(
        local.handler,
        preferences,
        local.writing,
        local.preferences.reads,
        connection,
        runs,
        local.fileCapture,
        heldFiles,
        existingRows,
        profileArrivals,
        choiceFollowing,
        backupBeforeChange = { true },
    )

    val folders get() = local.titleFolders
    private val accountServer = AccountServer(connection, clients)
    private val libraryTitles = LocalLibraryTitles(local.handler, preferences)
    val localProgress = LocalSendingProgress(local.handler, libraryTitles, fileRule)
    private val fileContents = LocalFileContents(local.files.directories)
    private val localUploads = LocalTitleUploads(
        local.handler,
        local.writing,
        accountServer,
        fileRule,
        lazyOf(folders),
        fileContents,
        localProgress,
    )
    private val fileLocks = LocalFileLocks()
    private val fileParts = LocalFileParts(
        local.handler,
        accountServer,
        fileContents,
        folders.storage,
        folders.fileSystem,
        local.files.directories,
    )
    val localDownloads =
        LocalFileDownloads(local.handler, folders.storage, folders.fileSystem, fileParts, fileLocks, lazyOf(folders))
    val localRemoval = LocalFileRemoval(local.handler, folders.fileSystem, fileParts, fileLocks)
    val localDeletions = LocalFileDeletions(
        local.handler,
        folders.storage,
        folders.fileSystem,
        localDownloads,
        fileParts,
        fileLocks,
    )
    val holdings =
        LocalTitleHoldings(local.handler, libraryTitles, deviceChoices, connection, local.writing, runs)
    val titleDeletion = LocalTitleDeletion(local.handler, holdings, local.writing, runs)

    /** The folders of the titles that joined the library, each after a `+`, and of those that left it, after a `-`. */
    val libraryChanges: MutableList<String> = Collections.synchronizedList(mutableListOf())

    /** What happens as a title joins the library, before that is done. */
    var onJoining: suspend () -> Unit = {}

    /** Takes in every title, and lets it go again. */
    private val titleLibrary = object : LocalTitleLibrary {
        override suspend fun add(title: LocalTitleKey, profileUuid: String, categoryId: Long?): Boolean {
            libraryChanges += "+${title.folder}"
            onJoining()
            return true
        }

        override suspend fun remove(title: LocalTitleKey): Boolean {
            libraryChanges += "-${title.folder}"
            return true
        }
    }
    val libraryRequests =
        LocalLibraryRequests(local.handler, connection, titleLibrary, holdings, local.writing, runs)
    private val placesReading = Job()
    private val places = LocalTitlePlaces(
        SyncedLocalTitles(
            local.handler,
            preferences,
            connection,
            directory,
            LocalFilePictures(accountServer, clients),
            localDownloads,
            localRemoval,
            LocalTitleKeeping(
                local.handler,
                preferences,
                local.preferences.profiles,
                ProfileDatabase(local.handler),
                runs,
            ),
            runs,
        ),
        folders.fileSystem,
        folders.storage,
        CoroutineScope(Dispatchers.IO + placesReading),
    )
    val titleCheck = LocalTitleCheck(
        local.handler,
        lazyOf(folders),
        fileContents,
        LocalFileRecords(local.handler, local.writing, lazyOf(folders), libraryTitles),
        LocalTitleInsides(local.handler, local.writing, lazyOf(folders), localUploads, libraryTitles),
    )
    val titleChoices = LocalTitleChoices(local.handler, preferences, libraryTitles, places, local.writing, runs)
    val arrivals = SettingArrivals(
        local.handler,
        directory,
        choiceChanges,
        preferences,
        local.preferences.writes,
        local.arrivedBatches,
    )
    private val deviceChanges = DeviceListChanges()
    val account = SyncAccount(
        clients, connection, tokens, naming, capture, runs, resync, firstSync, directory, disconnection,
        deviceChanges,
    )
    val live = LiveUpdates(
        connection,
        clients,
        network,
        runs,
        deviceChanges,
        handOff,
        preferences,
        messageInbox,
        changeRule,
    )
    val triggers = SyncTriggers(
        runs,
        live,
        LocalChanges(local.driver),
        work,
        connection,
        preferences,
        local.handler,
        local.preferences.profiles,
        handOff,
        changeRule,
        fileRule,
        DeviceListFollowing(deviceChanges, account),
        disconnection,
        LocalTitleUpkeep(
            LocalTitleSending(
                local.handler,
                libraryTitles,
                titleCheck,
                localUploads,
                connection,
                fileRule,
                runs,
                localProgress,
            ),
            LocalFileUpdates(local.handler, localDownloads, lazyOf(folders), fileParts, places, fileRule, runs),
            localDeletions,
            LocalTitleNews(local.handler, folders.storage, folders.fileSystem, titleLibrary) { emptySet() },
            KeptTitlesJoining(local.handler, preferences, titleLibrary, libraryRequests),
            libraryRequests,
            holdings,
        ),
        localProgress,
        network,
    )
    val status = SyncStatusFlow(
        connection,
        clients,
        runs,
        network,
        local.pending,
        local.questions,
        local.held,
        PendingFiles(local.handler, preferences, localProgress),
        fileRule,
        steps,
        preferences,
        live,
        BackupPreferences(local.preferences.profiles.basePreferenceStore()),
    )

    /**
     * Joins [accountId] with a link code, to sync with it as a person who picks Sync and back up does; joining starts a
     * run of its own, which [sync] waits for or follows.
     */
    suspend fun join(server: TestSyncServer, accountId: Long) {
        val joined = account.redeemLinkCode(server.address, server.linkCode(accountId))
            .shouldBeInstanceOf<JoinResult.Joined>()
        if (joined.next == AfterJoin.ASKS_USE) account.startSyncing().shouldBeInstanceOf<AccountCall.Done<Boolean>>()
    }

    suspend fun sync(): SyncOutcome = runs.runAndWait()

    /** Looks at the folders of the local titles it sends once and sends what the server lacks of them, then syncs. */
    suspend fun sendLocalTitles() {
        val titles = libraryTitles.all().filter { it.isSent }.map { it.id }
        titles.forEach { val _ = titleCheck.check(it, deviceId(), onRecorded = {}) }
        titles.forEach { localUploads.send(it, onSent = {}) shouldNotBe null }
        sync() shouldBe SyncOutcome.SYNCED
    }

    suspend fun sendNote(text: String, to: SyncingTestDevice) {
        val body = MessageBody(kind = NOTE, kindVersion = 1, payload = text.encodeToByteArray())
        messaging.send(to.connection.state().device, body, lifetime = 1.hours)
    }

    /** A client of the account this device is linked to, for a test to look at the server's side. */
    suspend fun client(): SyncServerClient =
        clients.of(checkNotNull(connection.state().server), checkNotNull(connection.token()))

    /**
     * What sync carries of this device's data: chapters neither read nor bookmarked come from the source on every
     * device, not from sync.
     */
    suspend fun library() = local.library().filterNot { it.startsWith("[\"chapter\"") && it.endsWith(",0,0]") }

    suspend fun sql(vararg statements: String) = local.sql(*statements)

    suspend fun entryId(url: String): Long = local.entryId(url)

    suspend fun deviceId(): DeviceId = checkNotNull(connection.state().device)

    override fun close() {
        // Joining and changing a sync choice start runs a test may not wait for, the triggers a test started and the
        // look at the local titles' folders go on by themselves, and a run that synced has download requests looked at
        // after it; closing the database under any of them fails
        runBlocking {
            triggers.stop()
            placesReading.cancelAndJoin()
            runs.awaitIdle()
            downloadRequestInbox.awaitIdle()
        }
        local.close()
    }

    companion object {
        /** The only kind of message a test device takes. */
        const val NOTE = "note"
    }

    /** The platform's store for the token, which outlives the app: a test hands one to the device it opens again. */
    class MemoryTokens : DeviceTokenStore {
        @Volatile
        private var token: String? = null

        /** Reads fail as a locked keyring's do. */
        @Volatile
        var unreadable = false

        override val isAvailable = true

        override fun read(): String? {
            if (unreadable) throw IOException("The keyring is locked")
            return token
        }

        override fun allowAsking() = Unit

        override fun write(token: String?) {
            this.token = token?.takeIf(String::isNotBlank)
        }
    }

    /** On Wi-Fi until a test puts it on mobile data or takes the network away. */
    class Network : NetworkConnectivity {
        private val state = MutableStateFlow(NetworkState(hasNetwork = true, isOnline = true, isMetered = false, true))

        /** Holds up whoever asks for the network now, such as a run before its first call to the server. */
        @Volatile
        var beforeAnswer: () -> Unit = {}

        fun onWifi(wifi: Boolean) {
            state.value = NetworkState(hasNetwork = true, isOnline = true, isMetered = !wifi, countsAsWifi = wifi)
        }

        fun offline() {
            state.value = NetworkState(hasNetwork = false, isOnline = false, isMetered = false, countsAsWifi = false)
        }

        override fun state() = state

        override fun switches(): Flow<Unit> = state.drop(1).map { }

        override fun current(): NetworkState {
            beforeAnswer()
            return state.value
        }

        override val tellsWifiApart = true
    }

    class RecordedBackgroundWork : SyncBackgroundWork {
        @Volatile
        var periodic = false
            private set

        override fun keepConnected(connected: Boolean) = Unit

        override suspend fun schedulePeriodic(enabled: Boolean, every: Duration) {
            periodic = enabled
        }

        override fun handOff() = Unit

        override fun handOffOnWifi() = Unit

        override fun retry() = Unit

        override fun longRun(onMetered: Boolean) = Unit

        override fun dropLongRun() = Unit

        override fun sendLocalTitles() = Unit

        override fun dropLocalTitles() = Unit

        override fun allowsBackgroundSync() = true
    }
}
