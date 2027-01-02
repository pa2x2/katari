package app.katari.android.di

import app.katari.android.picture.AndroidPictureExport
import app.katari.core.platform.picture.PictureExport
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.Binds

@BindingContainer
interface PictureBindings {
    @Binds
    val AndroidPictureExport.pictureExport: PictureExport
}
