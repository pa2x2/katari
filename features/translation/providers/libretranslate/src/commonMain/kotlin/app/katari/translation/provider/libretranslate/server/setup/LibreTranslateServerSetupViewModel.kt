package app.katari.translation.provider.libretranslate.server.setup

import androidx.lifecycle.ViewModel
import app.katari.translation.provider.libretranslate.protocol.LibreTranslateService
import app.katari.translation.provider.libretranslate.server.LibreTranslateServerConnection
import app.katari.translation.provider.server.SecretStore
import app.katari.translation.provider.server.call.ServerCallException
import app.katari.translation.provider.server.call.ServerCallFailure
import app.katari.translation.provider.server.call.ServerProblems
import app.katari.translation.provider.server.setup.ServerSetupCoordinator
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metrox.viewmodel.ViewModelKey

/**
 * The connection [LibreTranslateServerSetupScreen] shows when it opens, and what tests and saves the one the user
 * enters.
 */
@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class)
class LibreTranslateServerSetupViewModel internal constructor(
    connection: LibreTranslateServerConnection,
    secrets: SecretStore,
    problems: ServerProblems,
) : ViewModel() {
    private val configuration = connection.configuration

    val initialEndpoint: String = configuration.endpoint?.toString().orEmpty()
    val initialApiKey: String = configuration.askForApiKey().orEmpty()
    val keyStorage = secrets.texts.serverKeyNote

    val coordinator = ServerSetupCoordinator(
        tryOut = { endpoint, apiKey -> connection.client(endpoint, apiKey).tryOut() },
        problems = problems,
        saveConfiguration = configuration::save,
    )
}

private suspend fun LibreTranslateService.tryOut() {
    val source = languages().firstOrNull { language -> language.targets.any { it != language.code } }
        ?: throw ServerCallException(ServerCallFailure.InvalidAnswer)
    val _ = translate(ServerSetupCoordinator.SAMPLE_TEXT, source.code, source.targets.first { it != source.code })
}
