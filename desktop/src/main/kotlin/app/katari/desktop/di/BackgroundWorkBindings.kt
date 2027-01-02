package app.katari.desktop.di

import app.katari.core.work.BackgroundWork
import app.katari.desktop.work.DesktopBackgroundWork
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.Binds

@BindingContainer
interface BackgroundWorkBindings {
    @Binds
    val DesktopBackgroundWork.backgroundWork: BackgroundWork
}
