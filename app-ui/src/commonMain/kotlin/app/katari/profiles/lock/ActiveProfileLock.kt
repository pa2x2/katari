package app.katari.profiles.lock

import app.katari.core.platform.PlatformContext
import app.katari.profiles.core.ProfileManager
import app.katari.profiles.ui.ProfileUnlock
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import eu.kanade.tachiyomi.core.security.SecurityPreferences
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

/**
 * Whether the open profile is held locked: from the app's start until a profile opens, and again once the user has
 * been away from the app past its "Lock when idle" time. While it is held and the profile asks for an unlock, each
 * platform covers the profile's screens until the user unlocks it: Android with its unlock screen, a desktop window
 * with its profile gate.
 */
@SingleIn(AppScope::class)
@Inject
class ActiveProfileLock(
    private val profileManager: ProfileManager,
    private val security: SecurityPreferences,
    private val profileUnlock: ProfileUnlock,
    private val context: PlatformContext,
) {
    private val held = MutableStateFlow(true)

    val isHeld: StateFlow<Boolean> = held.asStateFlow()

    /**
     * Whether opening [profileId] must ask for the unlock now: the open profile while it is held, any other once its
     * own "Lock when idle" time has run out.
     */
    fun requiresUnlock(profileId: Long): Boolean = if (profileId == profileManager.activeProfileId) {
        held.value && profileManager.profileRequiresUnlock(profileId)
    } else {
        profileManager.profileRequiresAuthNow(profileId)
    }

    /** The user has just authenticated to open [profileId]; that also lets the open profile go. */
    fun unlocked(profileId: Long) {
        profileManager.markProfileAuthenticated(profileId)
        release()
    }

    /** Waits until the open profile's screens may show. */
    suspend fun awaitOpen() {
        if (profileManager.profileRequiresUnlock(profileManager.activeProfileId)) held.first { !it }
    }

    fun release() {
        held.value = false
    }

    /** Another profile can open over a held one, so the profile's own unlock is taken back too. */
    fun hold() {
        profileManager.markProfileLocked(profileManager.activeProfileId)
        held.value = true
    }

    /**
     * Holds the lock again once the user has been away from the app ([isAway]) for the open profile's "Lock when idle"
     * time: "Always" as soon as they leave, "Never" not at all. Only where the platform can ask for the unlock, without
     * which the profile couldn't open again. Runs until cancelled.
     */
    suspend fun holdAfterAbsence(isAway: Flow<Boolean>) =
        holdAfterAbsence(isAway, idleLimit = ::idleLimit, clock = Clock.System, hold = ::hold)

    /** How long the user may be away before the lock holds again; null when it won't. */
    private fun idleLimit(): Duration? {
        if (held.value || !security.useAuthenticator.get() || !profileUnlock.isAvailable(context)) return null
        return when (val minutes = security.lockAppAfter.get()) {
            SecurityPreferences.LOCK_NEVER -> null
            SecurityPreferences.LOCK_ALWAYS -> Duration.ZERO
            else -> minutes.minutes
        }
    }
}

/**
 * Calls [hold] once the user has been away for [idleLimit]. It holds while they are still away, so what was open stops
 * showing, and checks the time away on the [clock] again when they return: the wait alone stops while the device
 * sleeps.
 */
internal suspend fun holdAfterAbsence(
    isAway: Flow<Boolean>,
    idleLimit: () -> Duration?,
    clock: Clock,
    hold: () -> Unit,
) {
    var leftAt: Instant? = null
    // A return cancels the wait, and each absence starts its own
    isAway.distinctUntilChanged().collectLatest { away ->
        if (away) {
            val limit = idleLimit() ?: return@collectLatest
            leftAt = clock.now()
            delay(limit)
            hold()
        } else {
            val left = leftAt ?: return@collectLatest
            leftAt = null
            val limit = idleLimit() ?: return@collectLatest
            if (clock.now() - left >= limit) hold()
        }
    }
}
