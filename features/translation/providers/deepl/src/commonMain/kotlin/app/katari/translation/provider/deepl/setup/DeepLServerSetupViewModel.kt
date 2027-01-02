package app.katari.translation.provider.deepl.setup

import androidx.lifecycle.ViewModel
import app.katari.translation.provider.deepl.DeepLServerConnection
import app.katari.translation.provider.deepl.protocol.DeepLService
import app.katari.translation.provider.server.SecretStore
import app.katari.translation.provider.server.call.ServerCallException
import app.katari.translation.provider.server.call.ServerCallFailure
import app.katari.translation.provider.server.call.ServerProblems
import app.katari.translation.provider.server.setup.ServerSetupCoordinator
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metrox.viewmodel.ViewModelKey

/** The connection [DeepLServerSetupScreen] shows when it opens, and what tests and saves the one the user enters. */
@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class)
class DeepLServerSetupViewModel internal constructor(
    connection: DeepLServerConnection,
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

private suspend fun DeepLService.tryOut() {
    val languages = languages()
    val source = languages.sources.firstOrNull()
    // Targets may name a variant, such as EN-US for the source EN
    val target = languages.targets.firstOrNull { it.code.substringBefore('-') != source?.code?.substringBefore('-') }
    if (source == null || target == null) throw ServerCallException(ServerCallFailure.InvalidAnswer)
    val _ = translate(listOf(ServerSetupCoordinator.SAMPLE_TEXT), source.code, target.code, context = null)
}
