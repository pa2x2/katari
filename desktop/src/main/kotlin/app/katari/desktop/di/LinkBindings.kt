package app.katari.desktop.di

import app.katari.core.platform.link.LinkOpener
import app.katari.desktop.system.DesktopSystem
import app.katari.presentation.kit.feedback.AppMessages
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.Provides

@BindingContainer
object LinkBindings {
    @Provides
    fun linkOpener(system: DesktopSystem, messages: AppMessages): LinkOpener = system.linkOpener(messages)
}
