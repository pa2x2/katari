package eu.kanade.tachiyomi.ui.main.destination

import app.katari.core.metro.AppCoroutineScope
import app.katari.core.platform.PlatformContext
import app.katari.presentation.kit.feedback.AppMessages
import app.katari.profiles.core.ProfileManager
import app.katari.profiles.lock.ActiveProfileLock
import app.katari.profiles.ui.ProfileUnlock
import app.katari.profiles.ui.switcher.switchToProfile
import app.katari.sourcemigration.session.SourceMigrationSessionStore
import cafe.adriel.voyager.navigator.Navigator
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import tachiyomi.i18n.MR
import tachiyomi.i18n.error
import tachiyomi.i18n.platform.stringResource

/**
 * Opens [HomeDestination]s in the window's home, whatever asks for them: a notification, a launch or a link. A
 * destination in another profile switches to it first, asking for its unlock as the profile switcher does, and doesn't
 * open when the unlock doesn't happen. One that comes before the home has started, or while it starts again for a
 * profile switch, waits for it. Only the last one asked for opens. Used on the main thread.
 */
@Inject
@SingleIn(AppScope::class)
class HomeDestinations(
    private val profileManager: ProfileManager,
    private val profileUnlock: ProfileUnlock,
    private val lock: ActiveProfileLock,
    private val migrationSessions: SourceMigrationSessionStore,
    private val chapterOpener: HomeChapterOpener,
    private val messages: AppMessages,
    @AppCoroutineScope private val scope: CoroutineScope,
) {
    private var home: Home? = null
    private var waiting: Request? = null
    private var opening: Job? = null
    private val choosingProfile = MutableStateFlow(false)

    /**
     * Whether the home may be about to show another profile for a destination, one that waits included. That asks for
     * that profile's unlock rather than the open one's. It lasts until the destination shows, as the home goes on showing
     * the profile left while it loads the other.
     */
    val isChoosingProfile: StateFlow<Boolean> = choosingProfile.asStateFlow()

    fun open(destination: HomeDestination) {
        waiting = null
        carryOut(Request(destination)) { previous -> previous.cancelAndJoin() }
    }

    /** Drops what waits for a home that never started, such as one the app was closed before. */
    fun forgetWaiting() {
        waiting = null
        choosingProfile.value = false
    }

    /**
     * The home shows [navigator] for the active profile: when the app starts, which [isLaunch] tells, after each profile
     * switch, and when its window is recreated.
     */
    internal fun homeStarted(navigator: Navigator, context: PlatformContext, isLaunch: Boolean) {
        home = Home(navigator, context, profileManager.activeProfileId)
        val request = waiting ?: return
        waiting = null
        // The switch this home started for may still have work to finish
        carryOut(if (isLaunch) request.copy(startsApp = true) else request) { previous -> previous.join() }
    }

    internal fun homeEnded(navigator: Navigator) {
        if (home?.navigator === navigator) home = null
    }

    private fun carryOut(request: Request, endPrevious: suspend (Job) -> Unit) {
        val previous = opening
        // Started only once it is the one opening, which its own end checks
        val job = scope.launch(Dispatchers.Main.immediate, CoroutineStart.LAZY) {
            previous?.let { endPrevious(it) }
            try {
                val isProfileOpen = openProfileOf(request)
                // Held, it is the profile the home already had, and showing may wait for its unlock, not asked for so far
                if (isProfileOpen && lock.isHeld.value) choosingProfile.value = false
                if (isProfileOpen) show(request)
            } finally {
                if (opening === coroutineContext.job) choosingProfile.value = waiting != null
            }
        }
        opening = job
        // Set here, so nothing asks for the open profile's unlock before the job has looked at the destination
        choosingProfile.value = true
        job.start()
    }

    /** Whether [request]'s profile is open in the home; one the home has yet to start for waits. */
    private suspend fun openProfileOf(request: Request): Boolean {
        val home = home ?: return false.also { waiting = request }
        val destination = request.destination
        val profileId = if (destination is HomeDestination.SourceMigrationReview) {
            migrationSessions.get(destination.sessionId)?.takeIf { it.opensReview }?.profileId ?: return false
        } else {
            destination.profileId
        }
        if (profileId == null || profileId == profileManager.activeProfileId) return true
        val profile = profileManager.visibleProfiles.value.firstOrNull { it.id == profileId }
        if (profile == null) {
            logcat(LogPriority.INFO) { "Not opening $destination: its profile isn't shown" }
            return false
        }
        val _ = switchToProfile(home.context, profileManager, profileUnlock, lock, profile) {
            waiting = request.copy(switchedProfile = true)
        }
        return false
    }

    private suspend fun show(request: Request) {
        val destination = request.destination
        // These open a viewer, by themselves or by what they find, which would come up over the lock
        if (destination is HomeDestination.Chapter || destination is HomeDestination.Search) lock.awaitOpen()
        val home = home?.takeIf { it.profileId == profileManager.activeProfileId }
        if (home == null) {
            waiting = request
            return
        }
        // A viewer opens over what the home shows, and leaving it goes back there. A home just started for the chapter,
        // or that shows the profile left, has nothing to go back to, so the chapter's page goes under the viewer.
        if (destination !is HomeDestination.Chapter || request.startsApp || request.switchedProfile) {
            home.navigator.openHomeDestination(destination)
        }
        if (destination is HomeDestination.Chapter &&
            !chapterOpener.open(home.context, destination, home.profileId)
        ) {
            messages.show(home.context.stringResource(MR.strings.error))
        }
    }

    private class Home(val navigator: Navigator, val context: PlatformContext, val profileId: Long)

    /**
     * @property startsApp whether the app was started to open it.
     * @property switchedProfile whether the home switched to its profile to open it.
     */
    private data class Request(
        val destination: HomeDestination,
        val startsApp: Boolean = false,
        val switchedProfile: Boolean = false,
    )
}
