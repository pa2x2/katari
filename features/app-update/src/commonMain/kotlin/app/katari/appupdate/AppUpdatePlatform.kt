package app.katari.appupdate

import app.katari.appupdate.check.AvailableUpdate
import app.katari.appupdate.check.GithubAsset
import app.katari.core.common.platform.PlatformFacility
import app.katari.core.platform.PlatformContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

/**
 * What [AppUpdateController] needs from the platform it updates: which releases are the running app's, which file of a
 * release fits this build, and how that file gets downloaded, checked and installed.
 */
@PlatformFacility
interface AppUpdatePlatform {
    /** The GitHub repository the app is released from, as `owner/name`. */
    val repository: String

    /** How the app's release tags start, before the version. */
    val tagPrefix: String

    val installedVersion: String

    /** Whether this build tells the user of new releases; one that doesn't makes no automatic checks. */
    val checksForUpdates: Boolean

    /** Whether installing ends this process, rather than replacing the app while it keeps running. */
    val closesToInstall: Boolean

    /**
     * Whether the user installs new versions, from their [downloadPage], rather than the app. The app then asks to
     * restart once the system has put one in its place, as [replacedBy] tells.
     */
    val userInstalls: Boolean get() = false

    /** The web page the user gets [update] from where they install it. */
    fun downloadPage(update: AvailableUpdate): String = update.pageUrl

    /** The file of a release that installs over this build, or null when the release has none for it. */
    fun selectAsset(assets: List<GithubAsset>): GithubAsset?

    /** Deletes downloads the running app has already been updated past; runs before each automatic check. */
    suspend fun removeInstalledDownloads()

    /** Deletes every download, once a check finds nothing to update to. */
    fun clearDownloads()

    /**
     * Learns what else [update] brings along before it is offered, such as Android's mpv add-on. Throws
     * [AppUpdateException] when it can't be offered, such as a desktop release without a trusted signature.
     */
    suspend fun prepare(update: AvailableUpdate)

    /**
     * Downloads [update] and what it brings along. [onProgress] gets the share of all of it downloaded, 0–1, or null
     * while the size is unknown. Throws [AppUpdateException] when it fails.
     */
    suspend fun download(update: AvailableUpdate, onProgress: (Float?) -> Unit)

    /** Throws [AppUpdateException] unless the downloads of [update] are what they should be. */
    suspend fun verify(update: AvailableUpdate)

    /** Whether installing may start now; false waits for the user, such as for Android's install permission. */
    fun canInstall(): Boolean

    /** Takes the user to where they let the app install updates, which [canInstall] waits for. */
    fun openInstallPermission(context: PlatformContext) {}

    /**
     * Installs [update]. [onProgress] gets how far a platform that doesn't [closesToInstall] has come, 0–1, where it
     * can tell; the system shows its own progress of one that does.
     */
    suspend fun install(update: AvailableUpdate, onProgress: (Float) -> Unit): InstallResult

    /** Emits each time the app comes back to the front, where an install waiting for the user may go on. */
    val foregrounds: Flow<Unit> get() = emptyFlow()

    /** The app came back to the front, before an install waiting for the user goes on. */
    fun onForeground() {}

    /** Starts the app again on the version it installed, for [InstallResult.RestartToFinish], or on [replacedBy]'s. */
    fun restart() {}

    /** The version the system has put in this one's place while it runs, such as a package manager; null while none. */
    suspend fun replacedBy(): String? = null
}

enum class InstallResult {
    /** The new version replaced this one; on Android it ends this process. */
    Installed,

    /** The user turned the install down. */
    Cancelled,

    /** Installed, running once the app starts again. */
    RestartToFinish,
}
