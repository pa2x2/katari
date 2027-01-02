package app.katari.desktop.di

import app.katari.desktop.storage.DesktopDirectories
import app.katari.profiles.core.FilePlatformPreferenceFiles
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.Binds
import dev.zacsweers.metro.Provides
import okio.Path.Companion.toOkioPath
import tachiyomi.core.common.preference.PlatformPreferenceFiles
import tachiyomi.core.common.preference.PreferenceFilesDirectory

@BindingContainer
interface PreferenceBindings {
    @Binds
    val FilePlatformPreferenceFiles.preferenceFiles: PlatformPreferenceFiles

    companion object {
        @Provides
        fun preferenceFilesDirectory(directories: DesktopDirectories): PreferenceFilesDirectory =
            PreferenceFilesDirectory(directories.configuration.toOkioPath())
    }
}
