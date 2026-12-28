package app.katari.appupdate.push.firebase

import android.app.Application
import app.katari.appupdate.push.ReleasePush
import app.katari.core.metro.BasePreferenceStore
import com.google.firebase.FirebaseOptions
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.ElementsIntoSet
import dev.zacsweers.metro.Provides
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore

@ContributesTo(AppScope::class)
@BindingContainer
object FirebaseReleasePushBindings {
    /** None in a build that wasn't given a Firebase app. */
    @Provides
    @ElementsIntoSet
    fun releasePush(application: Application, @BasePreferenceStore store: PreferenceStore): Set<ReleasePush> {
        if (FirebaseOptions.fromResource(application) == null) return emptySet()
        return setOf(
            FirebaseReleasePush(
                registered = store.getBoolean(Preference.appStateKey("release_push_registered"), false),
                followsNightlies = store.getBoolean(Preference.appStateKey("release_push_follows_nightlies"), false),
            ),
        )
    }
}
