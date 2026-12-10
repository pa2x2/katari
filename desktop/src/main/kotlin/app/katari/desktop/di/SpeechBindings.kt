package app.katari.desktop.di

import app.katari.core.common.platform.DesktopOperatingSystem
import app.katari.tts.provider.speechdispatcher.SpeechDispatcherContribution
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
    fun speechProviders(operatingSystem: DesktopOperatingSystem): Set<TtsProviderContribution> =
        when (operatingSystem) {
            DesktopOperatingSystem.LINUX -> setOf(SpeechDispatcherContribution.provider)
        }

    @Provides
    @ElementsIntoSet
    fun speechEngines(operatingSystem: DesktopOperatingSystem): Set<TtsEngineContribution> = when (operatingSystem) {
        DesktopOperatingSystem.LINUX -> setOf(SpeechDispatcherContribution.engine())
    }
}
