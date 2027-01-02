package app.katari.desktop.di

import app.katari.desktop.source.PlatformGapErrorExplanation
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.Binds
import dev.zacsweers.metro.IntoSet
import eu.kanade.presentation.util.SourceErrorExplanation

@BindingContainer
interface EntryScreenBindings {
    @Binds
    @IntoSet
    val PlatformGapErrorExplanation.sourceErrorExplanation: SourceErrorExplanation
}
