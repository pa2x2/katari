package app.katari.desktop.di

import app.katari.core.metro.StartupWarmup
import app.katari.core.platform.locale.AppLocaleStore
import app.katari.core.platform.time.SystemClockFormat
import app.katari.desktop.appearance.LocaleFormatData
import app.katari.desktop.appearance.PreferenceAppLocaleStore
import app.katari.desktop.system.SystemAppearance
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.Binds
import dev.zacsweers.metro.IntoSet
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn

@BindingContainer
interface LanguageBindings {
    @Binds
    val PreferenceAppLocaleStore.appLocaleStore: AppLocaleStore

    companion object {
        @Provides
        fun systemClockFormat(appearance: SystemAppearance): SystemClockFormat = appearance.clockFormat

        /** The first screen to show a time would otherwise wait for the desktop's answer on the window thread. */
        @Provides
        @IntoSet
        fun systemClockFormatWarmup(clockFormat: () -> SystemClockFormat): StartupWarmup =
            StartupWarmup { val _ = clockFormat() }

        @Provides
        @IntoSet
        fun localeFormatDataWarmup(): StartupWarmup = StartupWarmup(LocaleFormatData::load)
    }
}
