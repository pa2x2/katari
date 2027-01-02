package app.katari.desktop.di

import app.katari.desktop.display.backend.DisplayBackend
import app.katari.desktop.display.scroll.natural.DesktopTouchpadSettings
import app.katari.desktop.display.scroll.natural.TouchpadPreferences
import app.katari.desktop.display.size.DesktopInterfaceSizeSetting
import app.katari.desktop.display.size.InterfaceSizePreferences
import app.katari.desktop.display.size.SessionScale
import app.katari.desktop.system.DesktopSystem
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.Binds
import dev.zacsweers.metro.IntoSet
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import eu.kanade.presentation.more.settings.screen.appearance.InterfaceSizeSetting
import eu.kanade.presentation.more.settings.screen.touchpad.TouchpadSettings
import tachiyomi.core.common.preference.InstalledProfilePreferenceOwner
import tachiyomi.core.common.preference.ProfilePreferenceOwnerId
import tachiyomi.core.common.preference.ProfilePreferenceOwnerInstaller

@BindingContainer
interface DisplayBindings {
    @Binds
    val DesktopInterfaceSizeSetting.interfaceSizeSetting: InterfaceSizeSetting

    @Binds
    val DesktopTouchpadSettings.touchpadSettings: TouchpadSettings?

    companion object {
        @Provides
        @SingleIn(AppScope::class)
        fun displayBackend(
            system: DesktopSystem,
            sessionScale: SessionScale,
            touchpadPreferences: TouchpadPreferences,
        ): DisplayBackend = system.displayBackend(sessionScale, touchpadPreferences)

        @Provides
        @SingleIn(AppScope::class)
        fun sessionScale(system: DesktopSystem): SessionScale = system.sessionScale()

        @Provides
        @SingleIn(AppScope::class)
        fun interfaceSizePreferencesOwner(
            owners: ProfilePreferenceOwnerInstaller,
        ): InstalledProfilePreferenceOwner<InterfaceSizePreferences> =
            owners.register(
                id = ProfilePreferenceOwnerId("desktop.interface-size"),
                factory = ::InterfaceSizePreferences,
            )

        @Provides
        @IntoSet
        fun interfaceSizePreferencesOwnerRegistration(
            owner: InstalledProfilePreferenceOwner<InterfaceSizePreferences>,
        ): InstalledProfilePreferenceOwner<*> = owner

        @Provides
        @SingleIn(AppScope::class)
        fun interfaceSizePreferences(
            owner: InstalledProfilePreferenceOwner<InterfaceSizePreferences>,
        ): InterfaceSizePreferences = owner.create()
    }
}
