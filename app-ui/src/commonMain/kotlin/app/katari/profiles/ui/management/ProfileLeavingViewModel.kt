package app.katari.profiles.ui.management

import androidx.lifecycle.ViewModel
import app.katari.core.metro.AppCoroutineScope
import app.katari.profiles.core.Profile
import app.katari.profiles.core.ProfileManager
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
 * Archives and deletes profiles, first leaving the profile through `switchAway` where it is the open one; nothing
 * changes when that didn't happen. Leaving a profile can start the screen again, and a large library takes a while to
 * delete, so both run in the app's scope.
 */
@Inject
@ViewModelKey
@ContributesIntoMap(AppUiScope::class)
class ProfileLeavingViewModel(
    private val profileManager: ProfileManager,
    @AppCoroutineScope private val appScope: CoroutineScope,
) : ViewModel() {
    val deleting: StateFlow<Boolean>
        field = MutableStateFlow(false)

    fun archive(profile: Profile, switchAway: (suspend () -> Boolean)?) {
        appScope.launchUI {
            if (switchAway != null && !switchAway()) return@launchUI
            withIOContext { profileManager.setProfileArchived(profile.id, archived = true) }
        }
    }

    /** [onFinished] hears of a failure, which leaves the profile whole. */
    fun delete(profile: Profile, switchAway: (suspend () -> Boolean)?, onFinished: (failed: Boolean) -> Unit) {
        if (deleting.value) return
        deleting.value = true
        appScope.launchUI {
            val failed = try {
                if (switchAway == null || switchAway()) {
                    withIOContext { profileManager.permanentlyDeleteProfile(profile.id) }
                }
                false
            } catch (e: Exception) {
                logcat(LogPriority.ERROR, e) { "Failed to delete a profile" }
                true
            } finally {
                deleting.value = false
            }
            onFinished(failed)
        }
    }
}
