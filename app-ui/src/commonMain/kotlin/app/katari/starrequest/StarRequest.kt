package app.katari.starrequest

import app.katari.core.metro.AppCoroutineScope
import app.katari.core.metro.BasePreferenceStore
import app.katari.ui.buildinfo.InstallTime
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days

/**
 * Asks for a star on GitHub once per device, from ten days after the app was installed until the person opens GitHub or
 * closes the request. Whether they gave the star isn't known.
 */
@Inject
@SingleIn(AppScope::class)
class StarRequest(
    @BasePreferenceStore store: PreferenceStore,
    installTime: InstallTime,
    @AppCoroutineScope scope: CoroutineScope,
) {
    private val answered = store.getBoolean(Preference.appStateKey("star_request_answered"), false)
    private val dueAt = installTime.instant + 10.days

    @OptIn(ExperimentalCoroutinesApi::class)
    val isDue: StateFlow<Boolean> = answered.changes()
        .transformLatest { answered ->
            if (!answered) delay(dueAt - Clock.System.now())
            emit(!answered)
        }
        .stateIn(scope, SharingStarted.Lazily, !answered.get() && Clock.System.now() >= dueAt)

    fun answer() {
        answered.set(true)
    }
}
