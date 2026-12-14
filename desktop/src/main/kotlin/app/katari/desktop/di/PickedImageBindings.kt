package app.katari.desktop.di

import app.katari.desktop.models.FilePickedImageDecoder
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.Binds
import eu.kanade.presentation.more.settings.screen.models.PickedImageDecoder

@BindingContainer
interface PickedImageBindings {
    @Binds
    val FilePickedImageDecoder.pickedImageDecoder: PickedImageDecoder
}
