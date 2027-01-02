package app.katari.desktop.update

import app.katari.appupdate.AppUpdateError
import app.katari.appupdate.AppUpdateException
import app.katari.appupdate.AppUpdatePlatform
import app.katari.appupdate.InstallResult
import app.katari.appupdate.check.AvailableUpdate
import app.katari.appupdate.check.GithubAsset
import app.katari.appupdate.check.GithubReleaseSource
import app.katari.appupdate.check.ReleaseVersion
import app.katari.appupdate.check.UpdateAsset
import app.katari.appupdate.download.UpdateDownloader
import app.katari.desktop.application.AppRestart
import app.katari.desktop.application.DesktopBuildInfo
import app.katari.desktop.application.classdata.ClassDataArchive
import app.katari.desktop.application.installation.AppInstallation
import app.katari.desktop.application.installation.SelfUpdate
import app.katari.desktop.application.installation.SystemPackageUpdate
import app.katari.desktop.release.DesktopRelease
import app.katari.desktop.release.SignedReleaseManifest
import app.katari.desktop.storage.DesktopDirectories
import app.katari.desktop.system.DesktopSystem
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import eu.kanade.tachiyomi.network.NetworkHelper
import tachiyomi.core.common.util.lang.withIOContext
import java.io.File

/**
 * The desktop app's updates: the release's package for the app's [AppInstallation], put in the installed app's place by
 * the app or by the user. The new version runs once the app restarts. Only a release whose [SignedReleaseManifest] the
 * app trusts is offered, and a package the app installs must match the digest signed there.
 */
@Inject
@SingleIn(AppScope::class)
class DesktopAppUpdatePlatform(
    network: NetworkHelper,
    private val system: DesktopSystem,
    directories: DesktopDirectories,
    private val releases: GithubReleaseSource,
    private val restart: AppRestart,
    private val installation: AppInstallation,
    private val classData: ClassDataArchive,
) : AppUpdatePlatform {

    private val downloader = UpdateDownloader(directories.cache.resolve("app-update").toFile(), network)

    override val repository: String = DesktopRelease.REPOSITORY

    override val tagPrefix: String = DesktopRelease.TAG_PREFIX

    override val installedVersion: String = DesktopBuildInfo.VERSION_NAME

    override val checksForUpdates: Boolean get() = installation.update != null

    override val closesToInstall: Boolean = false

    override val userInstalls: Boolean get() = installation.update is SystemPackageUpdate

    // The website offers only the newest stable version
    override fun downloadPage(update: AvailableUpdate): String =
        if (update.prerelease) update.pageUrl else system.downloadPage

    /** The update's package with its signed digest, from [prepare]. */
    @Volatile
    private var signedAsset: UpdateAsset? = null

    /** The downloaded package of the update being installed. */
    @Volatile
    private var downloaded: File? = null

    override fun selectAsset(assets: List<GithubAsset>): GithubAsset? {
        val update = installation.update ?: return null
        return assets.find { update.isPackageName(it.name) }
    }

    override suspend fun removeInstalledDownloads() {
        ReleaseVersion.parse(installedVersion)?.let(downloader::removeInstalled)
    }

    override fun clearDownloads() = downloader.clear()

    override suspend fun prepare(update: AvailableUpdate) {
        val manifest = update.release.assets.find { it.name == SignedReleaseManifest.fileName(update.version) }
            ?: throw AppUpdateException(AppUpdateError.Unsigned)
        val sha256 = SignedReleaseManifest.sha256(
            text = releases.fileText(manifest.downloadUrl) ?: throw AppUpdateException(AppUpdateError.Unsigned),
            version = update.version,
            file = update.asset.name,
            trustedKeys = DesktopRelease.updateKeys,
        )
        signedAsset = update.asset.copy(sha256 = sha256)
    }

    override suspend fun download(update: AvailableUpdate, onProgress: (Float?) -> Unit) {
        // Before the download, which is large, rather than after it
        installationUpdate().checkReplaceable()
        val asset = signedAsset?.takeIf { it.name == update.asset.name }
            ?: throw AppUpdateException(AppUpdateError.Unsigned)
        downloaded = downloader.download(update.version, asset, onProgress)
    }

    override suspend fun verify(update: AvailableUpdate) = withIOContext {
        val file = downloaded?.takeIf(File::isFile)
        if (file == null || !installationUpdate().isPackage(file)) {
            downloader.clear()
            throw AppUpdateException(AppUpdateError.Damaged)
        }
    }

    override fun canInstall(): Boolean = true

    override suspend fun install(update: AvailableUpdate, onProgress: (Float) -> Unit): InstallResult =
        withIOContext {
            val file = downloaded ?: throw AppUpdateException(AppUpdateError.Damaged)
            installationUpdate().replace(file)
            installation.launch()?.let { classData.buildForUpdate(it, onProgress) }
            InstallResult.RestartToFinish
        }

    override fun restart() = restart.request()

    override suspend fun replacedBy(): String? = withIOContext {
        (installation.update as? SystemPackageUpdate)?.installedVersion()?.takeIf { it != installedVersion }
    }

    private fun installationUpdate(): SelfUpdate = installation.update as? SelfUpdate
        ?: throw AppUpdateException(AppUpdateError.InstallFailed("The installation doesn't update itself"))
}
