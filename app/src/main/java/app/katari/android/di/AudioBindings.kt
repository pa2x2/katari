package app.katari.android.di

import app.katari.android.audio.AndroidAudioFocus
import app.katari.core.platform.audio.AudioFocus
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.Binds

@BindingContainer
interface AudioBindings {
    @Binds
    val AndroidAudioFocus.audioFocus: AudioFocus?
}
