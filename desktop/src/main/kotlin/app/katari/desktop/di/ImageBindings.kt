package app.katari.desktop.di

import app.katari.desktop.image.ApkExtensionIconSource
import app.katari.desktop.image.DesktopImageLoaderPlatform
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.Binds
import eu.kanade.tachiyomi.data.coil.ExtensionIconSource
import eu.kanade.tachiyomi.data.coil.ImageLoaderPlatform

@BindingContainer
interface ImageBindings {
    @Binds
    val DesktopImageLoaderPlatform.imageLoaderPlatform: ImageLoaderPlatform

    @Binds
    val ApkExtensionIconSource.extensionIconSource: ExtensionIconSource
}
