package app.katari.desktop.di

import app.katari.desktop.system.DesktopSystem
import app.katari.tts.spi.contribution.TtsEngineContribution
import app.katari.tts.spi.contribution.TtsProviderContribution
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ElementsIntoSet
import dev.zacsweers.metro.Provides

/** The speech providers of the operating system the app runs on, whose desktops each share their own speech service. */
@BindingContainer
object SpeechBindings {
    @Provides
    @ElementsIntoSet
    fun speechProviders(system: DesktopSystem): Set<TtsProviderContribution> = system.speechProviders

    @Provides
    @ElementsIntoSet
    fun speechEngines(system: DesktopSystem): Set<TtsEngineContribution> = system.speechEngines()
}
