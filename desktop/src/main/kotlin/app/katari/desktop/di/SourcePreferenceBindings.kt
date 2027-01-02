package app.katari.desktop.di

import app.katari.desktop.source.WindowSourcePreferencesDestination
import app.katari.desktop.storage.DesktopDirectories
import app.katari.extension.runtime.jvm.application.ExtensionApplication
import app.katari.extension.runtime.jvm.application.MainLooperThread
import app.katari.extension.runtime.jvm.application.WindowActivity
import app.katari.extension.runtime.jvm.preferences.DesktopSourcePreferenceFileStore
import app.katari.extension.runtime.jvm.preferences.SharedPreferencesDirectory
import app.katari.profiles.sourcepreferences.SourcePreferenceFileStore
import app.katari.profiles.sourcepreferences.SourcePreferenceFiles
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.Binds
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import eu.kanade.tachiyomi.extension.platform.ExtensionContexts
import eu.kanade.tachiyomi.ui.browse.source.preferences.SourcePreferencesDestination

/**
 * Sources' settings, each profile's own, in the configuration folder (`SourcePreferenceFiles` explains where), and the
 * contexts their settings screens are built with.
 */
@BindingContainer
interface SourcePreferenceBindings {
    @Binds
    val DesktopSourcePreferenceFileStore.sourcePreferenceFileStore: SourcePreferenceFileStore

    @Binds
    val WindowSourcePreferencesDestination.sourcePreferencesDestination: SourcePreferencesDestination

    companion object {
        @Provides
        @SingleIn(AppScope::class)
        fun desktopSourcePreferenceFileStore(directories: DesktopDirectories): DesktopSourcePreferenceFileStore =
            DesktopSourcePreferenceFileStore(
                SharedPreferencesDirectory(directories.configuration.resolve("source-settings"), MainLooperThread),
            )

        // The activity that stands for the window
        @Provides
        fun extensionContexts(windowActivity: WindowActivity, application: ExtensionApplication): ExtensionContexts =
            ExtensionContexts { windowActivity.activity ?: application }
    }
}
