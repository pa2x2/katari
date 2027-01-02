package app.katari.desktop.di

import app.katari.desktop.filechooser.toolkit.ToolkitFileChooser
import app.katari.desktop.system.DesktopSystem
import app.katari.presentation.kit.files.SystemFileChooser
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn

@BindingContainer
object FileChooserBindings {
    @Provides
    @SingleIn(AppScope::class)
    fun systemFileChooser(system: DesktopSystem): SystemFileChooser =
        system.fileChooser(fallback = ToolkitFileChooser())
}
