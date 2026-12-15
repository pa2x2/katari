package app.katari.image.enhancement.provider.sdwebui.setup

import androidx.lifecycle.ViewModel
import app.katari.image.enhancement.provider.sdwebui.connection.SdWebUiConnection
import app.katari.translation.provider.server.SecretStore
import app.katari.translation.provider.server.setup.ServerSetupCoordinator
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metrox.viewmodel.ViewModelKey

/** The connection [SdWebUiSetupScreen] shows when it opens, and what tests and saves the one the user enters. */
@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class)
class SdWebUiSetupViewModel internal constructor(
    connection: SdWebUiConnection,
    secrets: SecretStore,
) : ViewModel() {
    private val configuration = connection.configuration

    val initialEndpoint: String = configuration.endpoint?.toString().orEmpty()
    val initialSignIn: String = configuration.askForApiKey().orEmpty()
    val keyStorage = secrets.description

    val coordinator = ServerSetupCoordinator(
        verify = { endpoint, signIn ->
            val upscalers = connection.client(endpoint, signIn).upscalers()
            connection.upscalers.replace(upscalers)
            upscalers.isNotEmpty()
        },
        saveConfiguration = configuration::save,
    )
}
