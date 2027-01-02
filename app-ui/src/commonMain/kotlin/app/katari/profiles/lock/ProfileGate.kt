package app.katari.profiles.lock

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import app.katari.core.platform.PlatformContext
import app.katari.core.platform.currentPlatformContext
import app.katari.presentation.kit.dialog.LockScreen
import app.katari.presentation.kit.feedback.ScreenMessagesHost
import app.katari.presentation.kit.feedback.ScreenMessagesOverlay
import app.katari.presentation.kit.progress.LoadingIndicator
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.profiles.core.Profile
import app.katari.profiles.core.ProfileManager
import app.katari.profiles.core.ProfileStartupSnapshot
import app.katari.profiles.ui.ProfilePickerScene
import app.katari.profiles.ui.ProfileUnlock
import app.katari.ui.di.LocalAppUiGraph
import app.katari.ui.host.HomeLaunchState
import kotlinx.coroutines.launch

/**
 * Shows [content] once a profile is open in the window, which [launchState] keeps: after the profile picker when the
 * app asks for one at start, and after a locked profile's unlock, asked for over the picker, which stays when the
 * unlock doesn't happen. [startup] is what the host loaded before its window opened, or null for the gate to load it;
 * [onReady] is called once the picker shows.
 *
 * Where the platform covers a held profile itself ([ProfileUnlock.coversHeldProfile]), a locked profile opens under
 * that cover. Elsewhere the picker covers the screens of a profile held again ([ActiveProfileLock]), which keep their
 * state under it, and asks for the unlock at once. Neither does while a destination may open another profile; until
 * that is known and the destination shows, the held profile's screens are only hidden.
 */
@Composable
internal fun ProfileGate(
    launchState: HomeLaunchState,
    startup: ProfileStartupSnapshot?,
    onReady: () -> Unit,
    content: @Composable () -> Unit,
) {
    val graph = LocalAppUiGraph.current
    val profileManager = graph.profileManager
    val context = currentPlatformContext()
    val scope = rememberCoroutineScope()
    val currentOnReady by rememberUpdatedState(onReady)
    val gate = remember(context) {
        ProfileGateState(launchState, startup, profileManager, graph.profileUnlock, graph.activeProfileLock, context)
    }
    val visibleProfiles by profileManager.visibleProfiles.collectAsState()
    val activeProfile by profileManager.activeProfile.collectAsState()
    val opened by launchState.isProfileOpen.collectAsState()
    val held by graph.activeProfileLock.isHeld.collectAsState()
    val profiles = visibleProfiles.ifEmpty { gate.startup?.visibleProfiles.orEmpty() }

    LaunchedEffect(gate) { gate.load() }
    LaunchedEffect(gate, gate.unlocking) { gate.unlock() }
    LaunchedEffect(gate, opened) { if (opened) gate.letGoUnlessLocked() }
    LaunchedEffect(gate, opened, gate.startup, profiles, activeProfile?.id) {
        if (opened || gate.startup == null || gate.unlocking != null || profiles.size != 1) return@LaunchedEffect
        gate.openOnly(activeProfile ?: profiles.first())
    }
    val choosingProfile by graph.homeDestinations.isChoosingProfile.collectAsState()
    val locked = opened && held && activeProfile?.let { profileManager.profileRequiresUnlock(it.id) } == true
    val covered = locked && !choosingProfile && !graph.profileUnlock.coversHeldProfile
    LaunchedEffect(gate, covered) {
        if (covered) {
            activeProfile?.let(gate::askFor)
        } else if (opened) {
            gate.stopAsking()
        }
    }

    val picker: @Composable () -> Unit = {
        LaunchedEffect(Unit) { currentOnReady() }
        ScreenMessagesHost {
            Box {
                ProfilePickerScene(
                    profiles = profiles,
                    activeProfileId = activeProfile?.id,
                    isLocked = { profileManager.profileRequiresUnlock(it.id) },
                    onProfileSelected = { scope.launch { gate.select(it) } },
                )
                ScreenMessagesOverlay()
            }
        }
    }
    when {
        opened -> {
            val hidden = choosingProfile && (locked || gate.hidesProfile)
            gate.hidesProfile = hidden
            Veiled(hidden, content)
            if (covered) LockScreen(picker)
        }
        gate.startup == null || profiles.isEmpty() -> Box(Modifier.fillMaxSize(), Alignment.Center) {
            LoadingIndicator()
        }
        else -> picker()
    }
}

/**
 * Draws nothing of [content] while [hidden], and then fades it in, as the home's first frames still show the profile
 * left while the destination comes in.
 */
@Composable
private fun Veiled(hidden: Boolean, content: @Composable () -> Unit) {
    val shown = remember { Animatable(1f) }
    val fade = KatariTheme.motion.fade<Float>()
    LaunchedEffect(hidden) { if (hidden) shown.snapTo(0f) else shown.animateTo(1f, fade) }
    val veil = if (hidden || shown.value < 1f) {
        Modifier.graphicsLayer { alpha = if (hidden) 0f else shown.value }
    } else {
        Modifier
    }
    Box(veil, propagateMinConstraints = true) { content() }
}

private class ProfileGateState(
    private val launchState: HomeLaunchState,
    startup: ProfileStartupSnapshot?,
    private val profileManager: ProfileManager,
    private val profileUnlock: ProfileUnlock,
    private val lock: ActiveProfileLock,
    private val context: PlatformContext,
) {
    /** What the app starts with; null until it is loaded. */
    var startup by mutableStateOf(startup)
        private set

    /** The profile whose unlock is asked for. */
    var unlocking by mutableStateOf<Profile?>(null)
        private set

    /** Whether the held profile's screens are hidden, which the lock letting go for another profile doesn't end. */
    var hidesProfile = false

    private val canAuthenticate = profileUnlock.isAvailable(context)

    init {
        // Before the first frame where the host has loaded it, so that frame is the home's or the picker's
        startup?.let(::start)
    }

    suspend fun load() {
        if (launchState.isProfileOpen.value || startup != null) return
        startup = profileManager.loadStartupSnapshot().also(::start)
    }

    private fun start(startup: ProfileStartupSnapshot) {
        if (!launchState.isProfileOpen.value) open(startup.initialProfile, picksProfile = startup.shouldShowPicker)
    }

    /** The picker has only [profile] left to pick. */
    fun openOnly(profile: Profile) = open(profile, picksProfile = false)

    private fun open(profile: Profile?, picksProfile: Boolean) {
        val locked = profile != null && !profileUnlock.coversHeldProfile && lock.requiresUnlock(profile.id)
        when (profileGateStart(picksProfile, locked, canAuthenticate)) {
            ProfileGateStart.Open -> launchState.profileOpened()
            ProfileGateStart.Unlock -> unlocking = profile
            ProfileGateStart.Pick -> Unit
        }
    }

    suspend fun select(profile: Profile) {
        // Without a way to ask, the unlock tells why the profile stays shut
        if (lock.requiresUnlock(profile.id)) askFor(profile) else show(profile)
    }

    fun askFor(profile: Profile) {
        unlocking = profile
    }

    /** What the unlock was for has come about without it. */
    fun stopAsking() {
        unlocking = null
    }

    suspend fun unlock() {
        val profile = unlocking ?: return
        if (profileUnlock.unlock(context, listOf(profile.name))) {
            profileManager.markProfileAuthenticated(profile.id)
            show(profile)
        }
        unlocking = null
    }

    private suspend fun show(profile: Profile) {
        // Before the lock lets go, which would show the profile left
        if (profile.id != profileManager.activeProfileId) profileManager.setActiveProfile(profile.id)
        lock.release()
        launchState.profileOpened()
    }

    /** Nothing asks for the unlock of a profile without one, so opening it is what lets it go. */
    fun letGoUnlessLocked() {
        if (!profileManager.profileRequiresUnlock(profileManager.activeProfileId)) lock.release()
    }
}

internal enum class ProfileGateStart { Open, Unlock, Pick }

/**
 * How a profile opens that is [locked] or not, unless the user [picksProfile]. A locked one the platform can't ask the
 * unlock of never opens, and the picker lets the user choose another.
 */
internal fun profileGateStart(picksProfile: Boolean, locked: Boolean, canAuthenticate: Boolean): ProfileGateStart =
    when {
        picksProfile -> ProfileGateStart.Pick
        !locked -> ProfileGateStart.Open
        canAuthenticate -> ProfileGateStart.Unlock
        else -> ProfileGateStart.Pick
    }
