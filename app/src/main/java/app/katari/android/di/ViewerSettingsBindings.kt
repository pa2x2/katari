package app.katari.android.di

import app.katari.android.eink.AndroidEInkPanel
import app.katari.entry.interactions.reader.eink.EInkPanel
import app.katari.entry.viewer.settings.ui.device.ViewerDeviceControls
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.Binds
import eu.kanade.presentation.more.settings.screen.animeplayer.MpvPlayerEngineAddon
import eu.kanade.presentation.more.settings.screen.animeplayer.PlayerEngineAddon
import eu.kanade.presentation.more.settings.screen.viewer.AndroidViewerDeviceControls

@BindingContainer
interface ViewerSettingsBindings {
    @Binds
    val AndroidViewerDeviceControls.viewerDeviceControls: ViewerDeviceControls

    @Binds
    val AndroidEInkPanel.eInkPanel: EInkPanel?

    @Binds
    val MpvPlayerEngineAddon.playerEngineAddon: PlayerEngineAddon?
}
