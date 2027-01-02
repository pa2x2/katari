package app.katari.desktop.di

import app.katari.core.metro.AppCoroutineScope
import app.katari.desktop.presence.DesktopAppPresence
import app.katari.desktop.presence.ScreenLock
import app.katari.desktop.profile.DesktopProfileUnlock
import app.katari.desktop.system.DesktopSystem
import app.katari.profiles.core.FileProfileStore
import app.katari.profiles.core.ProfileStore
import app.katari.profiles.ui.ProfileUnlock
import app.katari.ui.host.AppPresence
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.Binds
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CoroutineScope
import tachiyomi.data.ActiveProfileProvider

@BindingContainer
interface ProfileBindings {
    @Binds
    val FileProfileStore.profileStore: ProfileStore

    @Binds
    val FileProfileStore.activeProfileProvider: ActiveProfileProvider

    @Binds
    val DesktopProfileUnlock.profileUnlock: ProfileUnlock

    @Binds
    val DesktopAppPresence.appPresence: AppPresence

    companion object {
        // The screen lock starts a profile's "Lock when idle" clock, as the app going to the background does on Android
        @Provides
        @SingleIn(AppScope::class)
        fun screenLock(system: DesktopSystem, @AppCoroutineScope scope: CoroutineScope): ScreenLock =
            system.screenLock(scope)
    }
}
