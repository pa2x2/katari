package app.katari.appupdate.mpvaddon

import android.content.Context
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.lifecycle.eventFlow
import app.katari.appupdate.AppUpdateError
import app.katari.appupdate.AppUpdateException
import app.katari.appupdate.AppUpdatePreferences
import app.katari.appupdate.download.UpdateDownloader
import app.katari.appupdate.install.AppUpdateInstaller
import app.katari.appupdate.install.ExpectedApk
import app.katari.appupdate.install.InstallOutcome
import app.katari.appupdate.install.UpdateApkVerifier
import app.katari.video.engine.mpv.addon.MpvAddon
import app.katari.video.engine.mpv.addon.MpvAddonPackage
import app.katari.video.engine.mpv.addon.MpvAddonProblem
import app.katari.video.engine.mpv.addon.MpvAddonState
import app.katari.video.engine.mpv.install.MpvAddonInstallError
import app.katari.video.engine.mpv.install.MpvAddonInstallState
import app.katari.video.engine.mpv.install.MpvAddonInstallStatus
import app.katari.video.engine.mpv.install.MpvAddonInstallation
import app.katari.video.engine.mpv.install.MpvAddonOffer
import app.katari.video.engine.mpv.install.isBusy
import eu.kanade.tachiyomi.BuildConfig
import eu.kanade.tachiyomi.util.system.isBenchmarkBuildType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.plus
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import java.io.File

/**
 * Installs and updates the mpv add-on from the libmpv releases: on request from the player or Settings, and through
 * the add-on update sheet the automatic check or Settings' check opens. Katari's own update uses its download, check and
 * install steps when the new Katari needs another add-on.
 *
 * A new add-on only takes effect after Katari restarts when this process has already loaded the libraries, so an
 * update installed then is followed by the restart prompt.
 */
internal class MpvAddonController(
    private val addon: MpvAddon,
    private val source: MpvAddonReleaseSource,
    private val downloader: UpdateDownloader,
    private val verifier: UpdateApkVerifier,
    private val installer: AppUpdateInstaller,
    private val preferences: AppUpdatePreferences,
    private val addonPreferences: MpvAddonUpdatePreferences,
    private val scope: CoroutineScope,
) : MpvAddonInstallation {

    private val mutableState = MutableStateFlow(MpvAddonInstallState())
    override val state: StateFlow<MpvAddonInstallState> = mutableState.asStateFlow()

    private val mutablePrompt = MutableStateFlow(MpvAddonPrompt())
    val prompt: StateFlow<MpvAddonPrompt> = mutablePrompt.asStateFlow()

    private val mutableCheck = MutableStateFlow<MpvAddonUpdateCheck>(MpvAddonUpdateCheck.Idle)
    val check: StateFlow<MpvAddonUpdateCheck> = mutableCheck.asStateFlow()

    /** The release behind [MpvAddonInstallState.offer]. */
    @Volatile
    private var release: MpvAddonRelease? = null
    private var job: Job? = null

    /** The APK waiting for the install permission. */
    private var waitingApk: File? = null

    init {
        ProcessLifecycleOwner.get().lifecycle.eventFlow
            .filter { it == Lifecycle.Event.ON_START }
            .onEach { onForeground() }
            .launchIn(scope + Dispatchers.Main)
    }

    /**
     * The check the app makes by itself, alongside Katari's own update check: opens the add-on update sheet when the
     * add-on is behind, unless its version was skipped. An install under way isn't looked past. Returns false when the
     * check failed, which stays quiet.
     */
    suspend fun checkAutomatically(): Boolean {
        if (!CHECKS_AUTOMATICALLY || !preferences.checksAutomatically.get() || state.value.status.isBusy) return true
        return try {
            findUpdate()?.let { update ->
                val skipped = !update.required && update.release.version == addonPreferences.skippedVersion.get()
                mutablePrompt.update { it.copy(update = update, sheetOpen = !skipped) }
            }
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logcat(LogPriority.WARN, e) { "mpv add-on update check failed" }
            false
        }
    }

    /** Checks on the user's request: a found update opens its sheet even when its version was skipped. */
    fun checkNow() {
        if (check.value == MpvAddonUpdateCheck.Checking) return
        mutableCheck.value = MpvAddonUpdateCheck.Checking
        scope.launch {
            mutableCheck.value = try {
                val update = findUpdate()
                if (update != null) {
                    mutablePrompt.update { it.copy(update = update, sheetOpen = true) }
                    MpvAddonUpdateCheck.Idle
                } else {
                    MpvAddonUpdateCheck.UpToDate
                }
            } catch (e: CancellationException) {
                mutableCheck.value = MpvAddonUpdateCheck.Idle
                throw e
            } catch (e: AppUpdateException) {
                MpvAddonUpdateCheck.Failed(e.error.toInstallError())
            } catch (e: Exception) {
                logcat(LogPriority.WARN, e) { "mpv add-on update check failed" }
                MpvAddonUpdateCheck.Failed(MpvAddonInstallError.GithubUnexpected)
            }
        }
    }

    override fun lookUp() {
        if (state.value.status.isBusy) return
        job = scope.launch { reportingFailure { val _ = find() } }
    }

    override fun install() {
        if (state.value.status.isBusy) return
        job = scope.launch {
            reportingFailure {
                val release = release ?: find() ?: return@reportingFailure
                mutableState.update { it.copy(status = MpvAddonInstallStatus.Downloading(0f)) }
                val apk = download(release) { progress ->
                    mutableState.update {
                        if (it.status is MpvAddonInstallStatus.Downloading) {
                            it.copy(status = MpvAddonInstallStatus.Downloading(progress))
                        } else {
                            it
                        }
                    }
                }
                verify(apk, release)
                installOrWait(apk)
            }
        }
    }

    override fun cancel() {
        if (state.value.status is MpvAddonInstallStatus.Downloading) job?.cancel()
    }

    override fun openInstallPermission(context: Context) = installer.openInstallPermission(context)

    fun openSheet() {
        if (prompt.value.update != null) mutablePrompt.update { it.copy(sheetOpen = true) }
    }

    /** "Not now": a download under way keeps going. */
    fun closeSheet() {
        mutablePrompt.update { it.copy(sheetOpen = false) }
        mutableState.update {
            if (it.status == MpvAddonInstallStatus.NeedsPermission) it.copy(status = MpvAddonInstallStatus.Idle) else it
        }
    }

    /** Only an optional update can be skipped: a required one is what keeps mpv working. */
    fun skipVersion() {
        val update = prompt.value.update ?: return
        if (!update.required) addonPreferences.skippedVersion.set(update.release.version)
        closeSheet()
    }

    fun closeRestartPrompt() {
        mutablePrompt.update { it.copy(restartOpen = false) }
    }

    /** Downloads [release]'s APK for Katari's own update, which installs it before Katari. */
    suspend fun download(release: MpvAddonRelease, onProgress: (Float?) -> Unit): File =
        downloader.download(release.version, release.apk, onProgress)

    suspend fun verify(apk: File, release: MpvAddonRelease) {
        val installed = (addon.state.value as? MpvAddonState.Installed)?.versionCode ?: 0L
        try {
            verifier.verify(
                apk,
                ExpectedApk(
                    packageName = MpvAddonPackage.NAME,
                    // Android refuses to install over a higher versionCode.
                    minVersionCode = maxOf(release.versionCode, installed),
                    intMetaData = MpvAddonPackage.GLUE_META_DATA to release.glue,
                ),
            )
        } catch (e: AppUpdateException) {
            if (e.error == AppUpdateError.Damaged || e.error == AppUpdateError.NotNewer) downloader.clear()
            throw e
        }
    }

    fun canInstall(): Boolean = installer.canInstall()

    /** Installs a verified add-on APK; Katari's own update calls it with the permission already granted. */
    suspend fun installVerified(apk: File): InstallOutcome {
        mutableState.update { it.copy(status = MpvAddonInstallStatus.Installing) }
        val outcome = installer.install(apk)
        when (outcome) {
            InstallOutcome.Installed -> onInstalled()
            InstallOutcome.Cancelled -> mutableState.update { it.copy(status = MpvAddonInstallStatus.Idle) }
        }
        return outcome
    }

    /** The update for the installed add-on; null when it is current or there is none installed to update. */
    private suspend fun findUpdate(): MpvAddonUpdate? {
        val installed = addon.read() as? MpvAddonState.Installed ?: return null
        // Android won't install over an add-on signed with another key.
        if (installed.problem == MpvAddonProblem.ForeignSigner) return null
        val requirement = addon.requirement
        val found = source.newest(requirement.glue, requirement.minVersionCode, requirement.abi)
        addonPreferences.lastCheckedAt.set(System.currentTimeMillis())
        if (found == null) return null
        val required = installed.problem != null
        if (!required && found.versionCode <= installed.versionCode) return null
        offer(found)
        return MpvAddonUpdate(found, required)
    }

    /** Looks up the add-on to offer, reporting a failure or a missing release in [state]. */
    private suspend fun find(): MpvAddonRelease? {
        mutableState.update { it.copy(status = MpvAddonInstallStatus.LookingUp) }
        val requirement = addon.requirement
        val found = source.newest(requirement.glue, requirement.minVersionCode, requirement.abi)
        if (found == null) {
            mutableState.update { it.copy(status = MpvAddonInstallStatus.Failed(MpvAddonInstallError.NoRelease)) }
            return null
        }
        offer(found)
        mutableState.update { it.copy(status = MpvAddonInstallStatus.Idle) }
        return found
    }

    private fun offer(found: MpvAddonRelease) {
        release = found
        mutableState.update {
            it.copy(offer = MpvAddonOffer(found.version, found.versionCode, found.apk.size))
        }
    }

    private suspend fun installOrWait(apk: File) {
        if (!installer.canInstall()) {
            waitingApk = apk
            mutableState.update { it.copy(status = MpvAddonInstallStatus.NeedsPermission) }
            return
        }
        waitingApk = null
        val _ = installVerified(apk)
    }

    private suspend fun onInstalled() {
        downloader.clear()
        val _ = addon.read()
        mutableState.update { it.copy(status = MpvAddonInstallStatus.Installed) }
        mutablePrompt.update {
            it.copy(update = null, sheetOpen = false, restartOpen = addon.isLoaded)
        }
    }

    private fun onForeground() {
        installer.onForeground()
        val apk = waitingApk ?: return
        if (state.value.status != MpvAddonInstallStatus.NeedsPermission || !installer.canInstall()) return
        job = scope.launch { reportingFailure { installOrWait(apk) } }
    }

    /** Runs [block], turning its failure into [MpvAddonInstallStatus.Failed]. */
    private suspend fun reportingFailure(block: suspend () -> Unit) {
        try {
            block()
        } catch (e: CancellationException) {
            mutableState.update { it.copy(status = MpvAddonInstallStatus.Idle) }
            throw e
        } catch (e: AppUpdateException) {
            fail(e.error.toInstallError())
        } catch (e: Exception) {
            logcat(LogPriority.ERROR, e) { "mpv add-on install failed" }
            fail(MpvAddonInstallError.InstallFailed(e.message))
        }
    }

    private fun fail(error: MpvAddonInstallError) {
        logcat(LogPriority.WARN) { "mpv add-on install failed: $error" }
        mutableState.update { it.copy(status = MpvAddonInstallStatus.Failed(error)) }
    }

    private companion object {
        /**
         * GitHub's add-on is signed with the release key, which a locally built Katari rejects, so debug builds only
         * check by themselves against a local release list. Benchmark builds have no prompt to offer an update in.
         */
        val CHECKS_AUTOMATICALLY = !isBenchmarkBuildType &&
            (!BuildConfig.DEBUG || BuildConfig.MPV_ADDON_RELEASES_URL.isNotEmpty())
    }
}

/** Settings' check for an update of the installed add-on; a found update is [MpvAddonPrompt.update]. */
internal sealed interface MpvAddonUpdateCheck {
    data object Idle : MpvAddonUpdateCheck
    data object Checking : MpvAddonUpdateCheck
    data object UpToDate : MpvAddonUpdateCheck
    data class Failed(val error: MpvAddonInstallError) : MpvAddonUpdateCheck
}

internal data class MpvAddonPrompt(
    val update: MpvAddonUpdate? = null,
    val sheetOpen: Boolean = false,
    /** An update was installed while this process runs the previous add-on's libraries. */
    val restartOpen: Boolean = false,
)

/** [required]: the installed add-on can't run with this Katari, so there is no skipping it. */
internal data class MpvAddonUpdate(
    val release: MpvAddonRelease,
    val required: Boolean,
)

internal fun AppUpdateError.toInstallError(): MpvAddonInstallError = when (this) {
    AppUpdateError.GithubUnreachable -> MpvAddonInstallError.Unreachable
    AppUpdateError.GithubRateLimited -> MpvAddonInstallError.RateLimited
    is AppUpdateError.GithubStatus -> MpvAddonInstallError.GithubStatus(code)
    AppUpdateError.GithubUnexpected -> MpvAddonInstallError.GithubUnexpected
    is AppUpdateError.DownloadFailed -> MpvAddonInstallError.DownloadFailed(detail)
    // NotNewer: the download isn't the add-on release it claims to be.
    AppUpdateError.Damaged, AppUpdateError.NotNewer -> MpvAddonInstallError.Damaged
    AppUpdateError.SignatureMismatch -> MpvAddonInstallError.SignatureMismatch
    AppUpdateError.InsufficientStorage -> MpvAddonInstallError.InsufficientStorage
    AppUpdateError.Incompatible -> MpvAddonInstallError.Incompatible
    is AppUpdateError.InstallFailed -> MpvAddonInstallError.InstallFailed(detail)
    // Raised by the desktop app alone
    is AppUpdateError.NotReplaceable -> MpvAddonInstallError.InstallFailed(path)
    AppUpdateError.Unsigned -> MpvAddonInstallError.Damaged
}
