package app.katari.android.di

import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.Binds
import eu.kanade.presentation.more.settings.screen.models.AndroidPickedImageDecoder
import eu.kanade.presentation.more.settings.screen.models.PickedImageDecoder

@BindingContainer
interface PickedImageBindings {
    @Binds
    val AndroidPickedImageDecoder.pickedImageDecoder: PickedImageDecoder
}
