package app.katari.desktop.di

import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.Binds
import eu.kanade.presentation.more.settings.screen.models.PickedImageDecoder
import eu.kanade.presentation.more.settings.screen.models.RegionPickedImageDecoder

@BindingContainer
interface PickedImageBindings {
    @Binds
    val RegionPickedImageDecoder.pickedImageDecoder: PickedImageDecoder
}
