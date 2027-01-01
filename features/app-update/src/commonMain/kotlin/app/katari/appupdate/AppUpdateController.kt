package app.katari.appupdate

import app.katari.appupdate.check.AvailableUpdate
import app.katari.appupdate.check.GithubReleaseSource
import app.katari.appupdate.check.ReleaseVersion
import app.katari.appupdate.check.isInstalledOrOlder
import app.katari.appupdate.check.selectUpdate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat

/**
 * The app's one update flow: finds a newer GitHub release of the running app, then downloads, checks and installs it
 * the way [platform] does. The update prompt and the About screen both show [state]; when the user was already told
 * about a version is kept in [AppUpdatePreferences], the rest lasts for the process.
 */
class AppUpdateController(
    private val preferences: AppUpdatePreferences,
    private val source: GithubReleaseSource,
    private val platform: AppUpdatePlatform,
    private val scope: CoroutineScope,
) {
    private val mutableState = MutableStateFlow(AppUpdateState())
    val state: StateFlow<AppUpdateState> = mutableState.asStateFlow()

    private var checkJob: Job? = null
    private var updateJob: Job? = null

    /** Whether a checked download waits for [AppUpdatePlatform.canInstall]. */
    @Volatile
    private var waitingToInstall = false

    init {
        platform.foregrounds.onEach { onForeground() }.launchIn(scope)
    }

    /**
     * The check the app makes by itself, which [app.katari.core.metro.AutomaticCheck] repeats: a found update opens the
     * prompt unless its version was skipped, and a failure stays quiet. Returns false when it failed in a way worth
     * retrying soon.
     */
    suspend fun checkAutomatically(): Boolean {
        if (!platform.checksForUpdates) return true
        platform.removeInstalledDownloads()
        if (!preferences.checksAutomatically.get()) return true
        return check(CheckMode.Automatic)
    }

    /**
     * Whether to tell the user of [version], which a push says was just released: one an automatic check would offer
     * and this run hasn't already found.
     */
    fun isNews(version: String, prerelease: Boolean): Boolean {
        val released = ReleaseVersion.parse(version) ?: return false
        val installed = ReleaseVersion.parse(platform.installedVersion) ?: return false
        return preferences.checksAutomatically.get() &&
            preferences.channel.get().offers(prerelease || released.isPrerelease) &&
            released > installed &&
            version != preferences.skippedVersion.get() &&
            version != state.value.update?.version
    }

    /**
     * Checks on the user's request, which changing the channel is too: a found update opens the prompt even if its
     * version was skipped, and a failure is reported.
     */
    fun checkNow() {
        scope.launch { val _ = check(CheckMode.User) }
    }

    fun startUpdate() {
        val current = state.value
        val update = current.update ?: return
        if (current.status.isBusy || current.status == AppUpdateStatus.Checking) return
        mutableState.update { it.copy(status = AppUpdateStatus.Downloading(0f)) }
        updateJob = scope.launch {
            try {
                platform.download(update) { progress ->
                    mutableState.update {
                        if (it.status is AppUpdateStatus.Downloading) {
                            it.copy(status = AppUpdateStatus.Downloading(progress))
                        } else {
                            it
                        }
                    }
                }
                install(update)
            } catch (e: CancellationException) {
                mutableState.update { it.copy(status = AppUpdateStatus.Available) }
                throw e
            } catch (e: AppUpdateException) {
                fail(e.error)
            } catch (e: Exception) {
                logcat(LogPriority.ERROR, e) { "App update failed" }
                fail(AppUpdateError.InstallFailed(e.message))
            }
        }
    }

    fun cancelDownload() {
        if (state.value.status is AppUpdateStatus.Downloading) updateJob?.cancel()
    }

    fun openSheet() {
        mutableState.update { it.copy(sheetOpen = it.hasPrompt) }
    }

    /** "Not now": the next automatic check asks again. A download under way keeps going. */
    fun closeSheet() {
        mutableState.update {
            it.copy(
                sheetOpen = false,
                // Waiting for a permission the user just declined to give would install out of the blue later.
                status = if (it.status == AppUpdateStatus.NeedsPermission) AppUpdateStatus.Available else it.status,
            )
        }
    }

    fun skipVersion() {
        state.value.update?.let { preferences.skippedVersion.set(it.version) }
        closeSheet()
    }

    fun restart() {
        if (state.value.status is AppUpdateStatus.ReadyToRestart) platform.restart()
    }

    /** Asks for a restart, once for each version, where [AppUpdatePlatform.replacedBy] names one. */
    fun lookForReplacement() {
        scope.launch {
            val ready = AppUpdateStatus.ReadyToRestart(platform.replacedBy() ?: return@launch)
            if (state.value.status == ready) return@launch
            checkJob?.cancel()
            mutableState.update { it.copy(status = ready, sheetOpen = true) }
        }
    }

    /** The app came back to the front, which is how an install that waited for the user goes on. */
    private fun onForeground() {
        platform.onForeground()
        if (!waitingToInstall || state.value.status != AppUpdateStatus.NeedsPermission || !platform.canInstall()) {
            return
        }
        val update = state.value.update ?: return
        updateJob = scope.launch {
            try {
                install(update)
            } catch (e: AppUpdateException) {
                fail(e.error)
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                logcat(LogPriority.ERROR, e) { "App update install failed" }
                fail(AppUpdateError.InstallFailed(e.message))
            }
        }
    }

    /**
     * Returns false when the check failed and is worth retrying soon; one that had no need to run, that a newer check
     * replaced, or that found only a release it refuses, didn't.
     */
    private suspend fun check(mode: CheckMode): Boolean {
        // Never swap the update out from under a download or install.
        if (state.value.status.isBusy) return true
        var failed = false
        // A newer check, say after a channel switch, replaces a running one.
        checkJob?.cancel()
        val job = scope.launch {
            mutableState.update { it.copy(status = AppUpdateStatus.Checking) }
            try {
                val update = selectUpdate(
                    releases = source.releases(platform.repository) {
                        it.isInstalledOrOlder(platform.tagPrefix, platform.installedVersion)
                    },
                    tagPrefix = platform.tagPrefix,
                    channel = preferences.channel.get(),
                    installedVersion = platform.installedVersion,
                    selectAsset = platform::selectAsset,
                )
                update?.let { platform.prepare(it) }
                preferences.lastCheckedAt.set(System.currentTimeMillis())
                if (update == null) platform.clearDownloads()
                val openSheet = update != null && when (mode) {
                    CheckMode.Automatic -> update.version != preferences.skippedVersion.get()
                    CheckMode.User -> true
                }
                mutableState.update {
                    AppUpdateState(
                        status = if (update != null) AppUpdateStatus.Available else AppUpdateStatus.UpToDate,
                        update = update,
                        sheetOpen = (it.sheetOpen && update != null) || openSheet,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logcat(LogPriority.WARN, e) { "App update check failed" }
                val error = (e as? AppUpdateException)?.error ?: AppUpdateError.GithubUnexpected()
                // GitHub answers the same until the refused release is replaced, so asking again soon only repeats it.
                if (error == AppUpdateError.Unsigned) {
                    preferences.lastCheckedAt.set(System.currentTimeMillis())
                } else {
                    failed = true
                }
                mutableState.update {
                    if (mode == CheckMode.Automatic) {
                        // Nobody asked for an automatic check, so its failure stays quiet.
                        it.copy(status = if (it.update != null) AppUpdateStatus.Available else AppUpdateStatus.Idle)
                    } else {
                        it.copy(status = AppUpdateStatus.Failed(error))
                    }
                }
            }
        }
        checkJob = job
        job.join()
        return !failed
    }

    private suspend fun install(update: AvailableUpdate) {
        platform.verify(update)
        if (!platform.canInstall()) {
            waitingToInstall = true
            mutableState.update { it.copy(status = AppUpdateStatus.NeedsPermission, sheetOpen = true) }
            return
        }
        waitingToInstall = false
        mutableState.update {
            it.copy(
                status = if (platform.closesToInstall) AppUpdateStatus.Installing else AppUpdateStatus.Preparing(null),
            )
        }
        val result = platform.install(update) { progress ->
            mutableState.update {
                // The last report may come after the install has ended
                if (it.status is AppUpdateStatus.Preparing) {
                    it.copy(status = AppUpdateStatus.Preparing(progress))
                } else {
                    it
                }
            }
        }
        when (result) {
            InstallResult.Installed -> mutableState.update { it.copy(sheetOpen = false) }
            InstallResult.Cancelled -> mutableState.update { it.copy(status = AppUpdateStatus.Available) }
            // The user may have closed the prompt to go on using the app meanwhile, and only it says the update is ready
            InstallResult.RestartToFinish -> mutableState.update {
                it.copy(status = AppUpdateStatus.ReadyToRestart(update.version), sheetOpen = true)
            }
        }
    }

    private fun fail(error: AppUpdateError) {
        logcat(LogPriority.WARN) { "App update failed: $error" }
        mutableState.update { it.copy(status = AppUpdateStatus.Failed(error)) }
    }

    private enum class CheckMode { Automatic, User }
}

/** A download or install is under way, or done and waiting for a restart, which a check must not replace. */
private val AppUpdateStatus.isBusy: Boolean
    get() = this is AppUpdateStatus.Downloading ||
        this == AppUpdateStatus.NeedsPermission ||
        this == AppUpdateStatus.Installing ||
        this is AppUpdateStatus.Preparing ||
        this is AppUpdateStatus.ReadyToRestart
