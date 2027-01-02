package app.katari.desktop.di

import app.katari.core.platform.picture.PictureExport
import app.katari.desktop.picture.DesktopPictureExport
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.Binds

@BindingContainer
interface PictureBindings {
    @Binds
    val DesktopPictureExport.pictureExport: PictureExport
}
