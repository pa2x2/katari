package app.katari.android.di

import app.katari.android.locale.AppCompatLocaleStore
import app.katari.android.time.DateFormatSystemClockFormat
import app.katari.core.platform.locale.AppLocaleStore
import app.katari.core.platform.time.SystemClockFormat
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.Binds

@BindingContainer
interface LanguageBindings {
    @Binds
    val AppCompatLocaleStore.appLocaleStore: AppLocaleStore

    @Binds
    val DateFormatSystemClockFormat.systemClockFormat: SystemClockFormat
}
