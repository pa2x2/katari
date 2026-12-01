package app.katari.backup.googledrive.account

import app.katari.backup.googledrive.api.DriveFailure
import app.katari.backup.googledrive.api.DriveFile
import app.katari.backup.googledrive.api.GoogleDriveApi
import app.katari.codesignin.AccessToken
import app.katari.codesignin.CodeSignIn
import app.katari.codesignin.CodeSignInFailure
import app.katari.codesignin.SignInCode
import app.katari.core.common.platform.ThisDevice
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import eu.kanade.domain.base.InstallationPreferences
import eu.kanade.tachiyomi.network.NetworkHelper
import eu.kanade.tachiyomi.network.withoutSourceHandling
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.toJavaDuration

/**
 * This device's Google Drive account: signing in and out, the access token Drive's calls use, and the Katari folder
 * with this device's folder in it, made on first use and found again by their private properties.
 */
@Inject
@SingleIn(AppScope::class)
class GoogleDriveAccount(
    private val codeSignIn: CodeSignIn,
    private val tokens: GoogleDriveTokens,
    private val preferences: GoogleDrivePreferences,
    private val thisDevice: ThisDevice,
    private val installation: InstallationPreferences,
    network: NetworkHelper,
) {
    private val api by lazy {
        val http = network.client.withoutSourceHandling().newBuilder()
            .connectTimeout(15.seconds.toJavaDuration())
            .readTimeout(1.minutes.toJavaDuration())
            // Backups can be large, so only the pauses within a call are limited
            .callTimeout(java.time.Duration.ZERO)
            .build()
        GoogleDriveApi(http, accessToken = { accessToken(fresh = false) }, freshToken = { accessToken(fresh = true) })
    }
    private val access = Mutex()
    private var current: AccessToken? = null
    private val folders = Mutex()

    val state: Flow<GoogleDriveState> = combine(
        preferences.account.changes(),
        preferences.accessRemoved.changes(),
        preferences.folderName.changes(),
        preferences.deviceFolderName.changes(),
        preferences.deviceFolderId.changes(),
    ) { account, removed, folder, deviceName, deviceId ->
        when {
            account.isEmpty() -> GoogleDriveState.SignedOut
            removed -> GoogleDriveState.AccessRemoved(account)
            else -> GoogleDriveState.SignedIn(
                account,
                folder,
                deviceName.ifEmpty {
                    thisDevice.platformName()
                },
                deviceId,
            )
        }
    }
        // The platform's name for the device may take a lookup, such as the computer's host name
        .flowOn(Dispatchers.IO)

    /** The Katari folder's name, as the person last gave it. */
    val folderName: String get() = preferences.folderName.get()

    /** False where this device has nowhere safe to keep the sign-in, such as a desktop without a keyring. */
    val canSignIn: Boolean get() = tokens.isAvailable

    /** A code for the person to enter on Google's page. */
    suspend fun requestCode(): SignInCode = codeSignIn.requestCode(GoogleDriveSignIn)

    /**
     * Waits until the person allowed [code], then keeps the sign-in and makes the Katari folder [folderName], or finds
     * the one already there, with this device's folder in it. [checkNow] makes it ask Google at once.
     */
    suspend fun signIn(code: SignInCode, folderName: String, checkNow: Flow<Unit>) {
        val grant = codeSignIn.awaitGrant(GoogleDriveSignIn, code, checkNow)
        withContext(Dispatchers.IO) { tokens.write(grant.refreshToken) }
        access.withLock { current = grant.access }
        val account = api.accountAddress()
        if (account != preferences.account.get()) forgetFolders()
        preferences.folderName.set(folderName.trim().ifEmpty { GoogleDrivePreferences.DEFAULT_FOLDER_NAME })
        preferences.accessRemoved.set(false)
        preferences.account.set(account)
        try {
            folders()
        } catch (e: IOException) {
            // The first backup makes them instead
        } catch (e: DriveFailure.Busy) {
            // Likewise
        }
    }

    /** Signs out here: Google drops the sign-in, and the backups stay in Drive. */
    suspend fun signOut() {
        val token = runCatching { withContext(Dispatchers.IO) { tokens.read() } }.getOrNull()
        if (token != null) {
            try {
                codeSignIn.revoke(GoogleDriveSignIn, token)
            } catch (e: IOException) {
                // Google drops it by itself once it goes unused; this device forgets it either way
            }
        }
        withContext(Dispatchers.IO) { tokens.write(null) }
        access.withLock { current = null }
        forgetFolders()
        preferences.accessRemoved.set(false)
        preferences.account.set("")
    }

    /** Gives the Katari folder the name [name], in Drive too once it is made. */
    suspend fun rename(name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        val id = preferences.folderId.get()
        if (id.isNotEmpty()) api.rename(id, trimmed)
        preferences.folderName.set(trimmed)
    }

    /**
     * Makes [call] with Drive's API and this device's folder in the Katari folder.
     *
     * @throws GoogleDriveSignedOut when nobody is signed in here, or Google stopped taking the sign-in.
     */
    internal suspend fun <T> withDrive(call: suspend (GoogleDriveApi, deviceFolder: String) -> T): T {
        if (preferences.account.get().isEmpty()) throw GoogleDriveSignedOut(accessRemoved = false)
        if (preferences.accessRemoved.get()) throw GoogleDriveSignedOut(accessRemoved = true)
        return try {
            call(api, folders())
        } catch (e: DriveFailure.Unauthorized) {
            // Even a fresh token was turned down
            preferences.accessRemoved.set(true)
            throw GoogleDriveSignedOut(accessRemoved = true)
        }
    }

    /** This installation's id, which marks its device folder and its backups. */
    internal fun installationId(): String = installation.installationId.get()

    /** The name of this device's folder, as it was made or as it will be; its backups carry it for Restore. */
    suspend fun deviceFolderName(): String = withContext(Dispatchers.IO) {
        preferences.deviceFolderName.get().ifEmpty { thisDevice.platformName() }
    }

    private suspend fun accessToken(fresh: Boolean): String = access.withLock {
        current?.takeIf { !fresh && it.expiresAt - EXPIRY_MARGIN > System.currentTimeMillis() }?.let { return it.value }
        val refreshToken = withContext(Dispatchers.IO) { tokens.read() }
            ?: throw GoogleDriveSignedOut(accessRemoved = false)
        val token = try {
            codeSignIn.refresh(GoogleDriveSignIn, refreshToken)
        } catch (e: CodeSignInFailure.Revoked) {
            preferences.accessRemoved.set(true)
            throw GoogleDriveSignedOut(accessRemoved = true)
        }
        current = token
        token.value
    }

    /** The id of this device's folder, after finding or making it and the Katari folder around it. */
    private suspend fun folders(): String = folders.withLock {
        val root = katariFolder()
        val known = preferences.deviceFolderId.get()
        val device = known.takeIf { it.isNotEmpty() }?.let { id -> existing(id)?.takeIf { root.id in it.parents } }
            ?: deviceFolder(root.id)
        preferences.deviceFolderId.set(device.id)
        preferences.deviceFolderName.set(device.name)
        device.id
    }

    private suspend fun katariFolder(): DriveFile {
        val known = preferences.folderId.get().takeIf { it.isNotEmpty() }?.let { existing(it) }
        val folder = known ?: run {
            val name = preferences.folderName.get()
            val query = "mimeType='${GoogleDriveApi.FOLDER_TYPE}' and " +
                DriveProperties.has(DriveProperties.KIND, DriveProperties.KIND_FOLDER) + " and trashed=false"
            api.list(query).firstOrNull { it.name == name }
                ?: api.createFolder(name, parent = null, mapOf(DriveProperties.KIND to DriveProperties.KIND_FOLDER))
        }
        preferences.folderId.set(folder.id)
        // The person may have renamed it in Drive
        preferences.folderName.set(folder.name)
        return folder
    }

    private suspend fun deviceFolder(root: String): DriveFile {
        val installation = installationId()
        val query = "'$root' in parents and mimeType='${GoogleDriveApi.FOLDER_TYPE}' and " +
            DriveProperties.has(DriveProperties.DEVICE, installation) + " and trashed=false"
        return api.list(query).firstOrNull() ?: run {
            val name = withContext(Dispatchers.IO) { thisDevice.platformName() }
            api.createFolder(name, root, mapOf(DriveProperties.DEVICE to installation))
        }
    }

    /** The file [id], or null once it is gone or in the trash. */
    private suspend fun existing(id: String): DriveFile? = try {
        api.file(id).takeIf { !it.trashed }
    } catch (e: DriveFailure.NotFound) {
        null
    }

    private fun forgetFolders() {
        preferences.folderId.delete()
        preferences.deviceFolderId.delete()
        preferences.deviceFolderName.delete()
    }

    private companion object {
        // A token this close to running out is refreshed first, so it doesn't lapse during a long call
        const val EXPIRY_MARGIN = 60_000L
    }
}

/** Nobody is signed in to Google Drive on this device, or Google stopped taking the sign-in ([accessRemoved]). */
class GoogleDriveSignedOut(val accessRemoved: Boolean) : Exception(
    if (accessRemoved) {
        "Katari's access to your Google Drive was removed. Sign in again"
    } else {
        "Not signed in to Google Drive on this device"
    },
)
