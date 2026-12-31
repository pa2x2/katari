package app.katari.sync.server

import app.katari.sync.server.account.FirstAdminSetup
import app.katari.sync.server.account.PasswordChange
import app.katari.sync.server.account.PasswordCheck
import app.katari.sync.server.account.PasswordHasher
import app.katari.sync.server.account.SyncedDataWipe
import app.katari.sync.server.activity.AccountActivity
import app.katari.sync.server.administration.AccountAdministration
import app.katari.sync.server.administration.AccountDeletion
import app.katari.sync.server.attemptlimit.AttemptLimiter
import app.katari.sync.server.backup.BackupTransfers
import app.katari.sync.server.config.ServerConfig
import app.katari.sync.server.device.AccountDevices
import app.katari.sync.server.device.DeviceAuthentication
import app.katari.sync.server.device.DeviceDescriptions
import app.katari.sync.server.device.DeviceRegistration
import app.katari.sync.server.device.VersionRefusals
import app.katari.sync.server.file.AccountRoom
import app.katari.sync.server.file.FileContentStore
import app.katari.sync.server.file.FileTransfers
import app.katari.sync.server.file.PartialFiles
import app.katari.sync.server.file.UnnamedUploads
import app.katari.sync.server.http.SupportedProtocolVersions
import app.katari.sync.server.invite.Invites
import app.katari.sync.server.live.AccountChanges
import app.katari.sync.server.live.ConnectedDevices
import app.katari.sync.server.localtitle.LocalTitles
import app.katari.sync.server.localtitle.StoredChapters
import app.katari.sync.server.localtitle.download.TitleDownloads
import app.katari.sync.server.localtitle.editor.LinkedPictures
import app.katari.sync.server.localtitle.editor.SeveralTitles
import app.katari.sync.server.localtitle.editor.TitleArranging
import app.katari.sync.server.localtitle.editor.TitleSaving
import app.katari.sync.server.localtitle.importing.FolderReading
import app.katari.sync.server.localtitle.importing.ImportFolder
import app.katari.sync.server.localtitle.importing.TitleImporting
import app.katari.sync.server.localtitle.importing.TitleImports
import app.katari.sync.server.localtitle.lookup.TitleLookUp
import app.katari.sync.server.message.DeviceMessages
import app.katari.sync.server.record.RecordEdits
import app.katari.sync.server.record.RecordPull
import app.katari.sync.server.record.RecordPush
import app.katari.sync.server.record.RecordsAhead
import app.katari.sync.server.record.SnapshotSummary
import app.katari.sync.server.resetcode.ResetCodes
import app.katari.sync.server.retention.DeletionMarkerRetention
import app.katari.sync.server.retention.RetentionSchedule
import app.katari.sync.server.retention.StorageCompaction
import app.katari.sync.server.retention.UnreferencedFileRetention
import app.katari.sync.server.storage.ServerStorage
import app.katari.sync.server.update.UpdateCheck
import app.katari.sync.server.websession.WebSessions
import java.security.SecureRandom
import kotlin.time.Clock

/** The composition of every service over one storage and data directory. */
class SyncServices(
    val config: ServerConfig,
    val storage: ServerStorage,
    val clock: Clock = Clock.System,
    val random: SecureRandom = SecureRandom(),
    deviceAppVersion: String? = null,
) {
    val passwords = PasswordHasher(random = random)
    val changes = AccountChanges()
    val connected = ConnectedDevices()
    val content = FileContentStore(config.dataDirectory)
    val attempts = AttemptLimiter(clock)
    val deviceDescriptions = DeviceDescriptions(deviceAppVersion)

    val passwordCheck = PasswordCheck(storage, passwords, attempts)

    val firstAdminSetup = FirstAdminSetup(storage, passwords, clock, random, attempts)
    val activity = AccountActivity(storage, clock)
    val registration =
        DeviceRegistration(storage, changes, passwordCheck, clock, random, attempts, deviceDescriptions, activity)
    val invites = Invites(storage, passwords, registration, clock, random, attempts)
    val resetCodes = ResetCodes(storage, passwords, registration, clock, random, attempts)
    val devices = AccountDevices(storage, changes, connected, clock, random, deviceDescriptions, activity)
    val accountDeletion = AccountDeletion(storage, passwordCheck, content, changes)
    val administration = AccountAdministration(storage, passwords, changes, accountDeletion, resetCodes, devices, clock)
    val passwordChange = PasswordChange(storage, passwords, passwordCheck)
    val dataWipe = SyncedDataWipe(storage, passwordCheck, content, changes, activity)
    val webSessions = WebSessions(storage, clock, random)
    val authentication = DeviceAuthentication(storage, clock)
    val versionRefusals = VersionRefusals(storage, SupportedProtocolVersions, clock)
    val messages = DeviceMessages(storage, changes, connected, clock)
    val push = RecordPush(storage, changes, activity)
    private val edits = RecordEdits(storage, changes, clock)
    val localTitles = LocalTitles(storage, edits)
    val pull = RecordPull(storage, config.pullPageSize, activity)
    val ahead = RecordsAhead(storage, config.pullPageSize)
    val snapshot = SnapshotSummary(storage)
    private val partialFiles = PartialFiles(content, clock)
    private val room = AccountRoom(storage, content, clock)
    val files = FileTransfers(storage, content, partialFiles, room, clock, config.maxFileBytes)
    val unnamedUploads = UnnamedUploads(content, partialFiles, files, config.maxFileBytes)
    private val storedChapters = StoredChapters(files)
    val titleArranging = TitleArranging(localTitles, storedChapters)
    val titleSaving = TitleSaving(localTitles, storedChapters, files, edits, clock)
    val severalTitles = SeveralTitles(localTitles, titleSaving)
    val linkedPictures = LinkedPictures()
    val titleDownloads = TitleDownloads(localTitles, files, random)

    /** Null where admins turned it off. */
    val titleLookUp = if (config.lookUpTitles) TitleLookUp() else null
    val folderReading = FolderReading(titleArranging)
    val titleImports = TitleImports(
        folder = config.importDirectory?.let(::ImportFolder),
        titles = localTitles,
        reading = folderReading,
        importing = TitleImporting(localTitles, files, titleArranging, titleSaving),
    )
    val backups = BackupTransfers(storage, content, room, clock, config.maxBackupBytes)
    val retention = RetentionSchedule(
        localTitles = localTitles,
        markers = DeletionMarkerRetention(storage, clock),
        files = UnreferencedFileRetention(storage, content, clock),
        partialFiles = partialFiles,
        devices = devices,
        invites = invites,
        resetCodes = resetCodes,
        webSessions = webSessions,
        messages = messages,
        activity = activity,
        compaction = StorageCompaction(storage),
    )
    val updates = UpdateCheck(ServerVersion.release)
}
