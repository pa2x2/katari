package app.katari.profiles.ui.management

import androidx.lifecycle.ViewModel
import app.katari.core.metro.AppCoroutineScope
import app.katari.profiles.core.Profile
import app.katari.profiles.core.ProfileManager
import app.katari.sync.client.connection.SyncConnection
import app.katari.sync.client.part.SyncChoiceChanges
import app.katari.ui.di.AppUiScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import logcat.LogPriority
import tachiyomi.core.common.util.lang.launchUI
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.core.common.util.system.logcat

/**
 * Archives and removes profiles, first leaving the profile through `switchAway` where it is the open one; nothing
 * changes when that didn't happen. Leaving a profile can start the screen again, and a large library takes a while to
 * remove, so both run in the app's scope.
 */
@Inject
@ViewModelKey
@ContributesIntoMap(AppUiScope::class)
class ProfileLeavingViewModel(
    private val profileManager: ProfileManager,
    private val syncChoices: SyncChoiceChanges,
    private val connection: SyncConnection,
    @AppCoroutineScope private val appScope: CoroutineScope,
) : ViewModel() {
    val removing: StateFlow<Boolean>
        field = MutableStateFlow(false)

    fun archive(profile: Profile, switchAway: (suspend () -> Boolean)?) {
        appScope.launchUI {
            if (switchAway != null && !switchAway()) return@launchUI
            withIOContext { profileManager.setProfileArchived(profile.id, archived = true) }
        }
    }

    /** [onFinished] hears of a failure, which leaves the profile whole. */
    fun delete(profile: Profile, switchAway: (suspend () -> Boolean)?, onFinished: (failed: Boolean) -> Unit) =
        remove(switchAway, onFinished) { profileManager.permanentlyDeleteProfile(profile.id) }

    /** Takes [profile] off this device, leaving it in the account; [onFinished] as for [delete]. */
    fun removeHere(profile: Profile, switchAway: (suspend () -> Boolean)?, onFinished: (failed: Boolean) -> Unit) =
        remove(switchAway, onFinished) { syncChoices.removeProfileHere(profile.uuid) }

    /** What [removeHere] would keep from the other devices, once what can be is sent; null when it is nothing. */
    suspend fun unsentOf(profile: Profile): UnsentChanges? = withIOContext {
        val count = syncChoices.changesNotSent(profile.uuid).takeIf { it > 0 } ?: return@withIOContext null
        UnsentChanges(count, server = connection.state().server?.host.orEmpty())
    }

    /** How many changes the [server] doesn't have. */
    data class UnsentChanges(val count: Int, val server: String)

    private fun remove(
        switchAway: (suspend () -> Boolean)?,
        onFinished: (failed: Boolean) -> Unit,
        removal: suspend () -> Unit,
    ) {
        if (removing.value) return
        removing.value = true
        appScope.launchUI {
            val failed = try {
                if (switchAway == null || switchAway()) withIOContext { removal() }
                false
            } catch (e: Exception) {
                logcat(LogPriority.ERROR, e) { "Failed to remove a profile" }
                true
            } finally {
                removing.value = false
            }
            onFinished(failed)
        }
    }
}
