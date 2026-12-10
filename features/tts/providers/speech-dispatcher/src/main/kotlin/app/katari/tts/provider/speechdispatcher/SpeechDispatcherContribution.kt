package app.katari.tts.provider.speechdispatcher

import app.katari.tts.provider.speechdispatcher.engine.SPEECH_DISPATCHER_PROVIDER_ID
import app.katari.tts.provider.speechdispatcher.engine.SpeechDispatcherEngine
import app.katari.tts.provider.speechdispatcher.engine.speechDispatcherCatalogEntry
import app.katari.tts.provider.speechdispatcher.engine.speechDispatcherPresentation
import app.katari.tts.provider.speechdispatcher.service.SpeechDispatcherLauncher
import app.katari.tts.provider.speechdispatcher.service.speechDispatcherAddress
import app.katari.tts.spi.contribution.TtsEngineContribution
import app.katari.tts.spi.contribution.TtsProviderContribution

/**
 * Speech Dispatcher as the app's speech provider and its engine, which the desktop app contributes on the operating
 * systems whose desktops run Speech Dispatcher.
 */
object SpeechDispatcherContribution {
    val provider: TtsProviderContribution = TtsProviderContribution(SPEECH_DISPATCHER_PROVIDER_ID)

    fun engine(): TtsEngineContribution {
        val environment = System.getenv()
        val catalogEntry = speechDispatcherCatalogEntry()
        return TtsEngineContribution(
            engine = SpeechDispatcherEngine(
                catalogEntry = catalogEntry,
                presentation = catalogEntry.speechDispatcherPresentation(),
                address = speechDispatcherAddress(environment, home = System.getProperty("user.home")),
                launcher = SpeechDispatcherLauncher(environment),
                clientName = clientName(),
            ),
        )
    }

    /** `user:application:component`, the shape Speech Dispatcher's clients name themselves in. */
    private fun clientName(): String {
        val user = System.getProperty("user.name").orEmpty().filter { it.isLetterOrDigit() || it in "._-" }
        return "${user.ifEmpty { "user" }}:katari:speech"
    }
}
