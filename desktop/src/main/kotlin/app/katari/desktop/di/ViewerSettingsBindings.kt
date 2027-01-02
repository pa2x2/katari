package app.katari.desktop.di

import app.katari.desktop.viewer.DesktopViewerDeviceControls
import app.katari.entry.viewer.settings.ui.device.ViewerDeviceControls
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.Binds

@BindingContainer
interface ViewerSettingsBindings {
    @Binds
    val DesktopViewerDeviceControls.viewerDeviceControls: ViewerDeviceControls
}
