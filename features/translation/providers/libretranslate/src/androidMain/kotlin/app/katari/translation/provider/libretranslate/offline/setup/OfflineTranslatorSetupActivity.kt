package app.katari.translation.provider.libretranslate.offline.setup

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import app.katari.presentation.kit.button.Button
import app.katari.presentation.kit.button.ButtonStyle
import app.katari.presentation.kit.field.TextField
import app.katari.presentation.kit.theme.KatariPreviewTheme
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.telemetry.NamedScreen
import app.katari.translation.provider.libretranslate.R
import app.katari.translation.provider.libretranslate.offline.OfflineTranslatorApplication
import app.katari.translation.provider.libretranslate.offline.OfflineTranslatorConfiguration
import app.katari.translation.provider.libretranslate.offline.OfflineTranslatorNetwork
import app.katari.translation.provider.libretranslate.protocol.LibreTranslateHttpClient
import app.katari.translation.provider.server.setup.components.ProviderInformationCard
import app.katari.translation.provider.server.setup.components.ProviderSetupHeader
import app.katari.translation.provider.server.setup.components.ProviderSetupScaffold
import app.katari.translation.provider.server.setup.components.ProviderSetupStatus
import app.katari.translation.provider.server.setup.components.ProviderSetupStatusPanel
import kotlinx.coroutines.launch
import tachiyomi.i18n.MR
import tachiyomi.i18n.action_done
import tachiyomi.i18n.translation_provider_status_failure
import tachiyomi.i18n.translation_provider_status_success
import tachiyomi.i18n.translation_provider_status_testing
import tachiyomi.presentation.core.i18n.stringResource

internal class OfflineTranslatorSetupActivity : AppCompatActivity(), NamedScreen {
    override val shownScreenName get() = "OfflineTranslatorSetupScreen"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val configuration = OfflineTranslatorConfiguration(applicationContext)
        val providerApplication = OfflineTranslatorApplication(applicationContext)
        val coordinator = OfflineTranslatorSetupCoordinator(configuration) { endpoint ->
            LibreTranslateHttpClient(
                httpClient = OfflineTranslatorNetwork.httpClient,
                endpoint = endpoint,
            )
        }
        setContent {
            KatariTheme {
                OfflineTranslatorSetupRoute(
                    initialPort = configuration.port.toString(),
                    coordinator = coordinator,
                    onOpenProvider = providerApplication::open,
                    onBack = ::finish,
                    onDone = ::finish,
                )
            }
        }
    }
}

@Composable
private fun OfflineTranslatorSetupRoute(
    initialPort: String,
    coordinator: OfflineTranslatorSetupCoordinator,
    onOpenProvider: () -> Boolean,
    onBack: () -> Unit,
    onDone: () -> Unit,
) {
    var port by rememberSaveable { mutableStateOf(initialPort) }
    var portInvalid by rememberSaveable { mutableStateOf(false) }
    var status by remember { mutableStateOf<ProviderSetupStatus?>(null) }
    val scope = rememberCoroutineScope()
    val testing = status == ProviderSetupStatus.Testing
    val readyMessage = stringResource(R.string.offline_translator_ready)
    val failureHeading = stringResource(MR.strings.translation_provider_status_failure)
    val connectionFailureMessage = stringResource(R.string.offline_translator_connection_failed)

    OfflineTranslatorSetupScreen(
        port = port,
        portInvalid = portInvalid,
        status = status,
        testing = testing,
        onPortChange = {
            port = it
            portInvalid = false
            status = null
        },
        onTest = {
            if (OfflineTranslatorConfiguration.parsePort(port) == null) {
                portInvalid = true
                return@OfflineTranslatorSetupScreen
            }
            status = ProviderSetupStatus.Testing
            scope.launch {
                status = when (coordinator.test(port)) {
                    OfflineTranslatorSetupResult.InvalidPort -> {
                        portInvalid = true
                        null
                    }
                    OfflineTranslatorSetupResult.Ready ->
                        ProviderSetupStatus.Success(readyMessage)
                    OfflineTranslatorSetupResult.ConnectionFailed ->
                        ProviderSetupStatus.Failure(failureHeading, connectionFailureMessage)
                }
            }
        },
        onOpenProvider = {
            if (!onOpenProvider()) {
                status = ProviderSetupStatus.Failure(failureHeading, connectionFailureMessage)
            }
        },
        onBack = onBack,
        onDone = onDone,
    )
}

@Composable
private fun OfflineTranslatorSetupScreen(
    port: String,
    portInvalid: Boolean,
    status: ProviderSetupStatus?,
    testing: Boolean,
    onPortChange: (String) -> Unit,
    onTest: () -> Unit,
    onOpenProvider: () -> Unit,
    onBack: () -> Unit,
    onDone: () -> Unit,
) {
    ProviderSetupScaffold(title = stringResource(R.string.offline_translator_setup_title), onBack = onBack) {
        ProviderSetupHeader(
            artwork = painterResource(R.drawable.ic_offline_translator),
            title = stringResource(R.string.offline_translator_setup_title),
            description = stringResource(R.string.offline_translator_setup_description),
        )
        ProviderInformationCard(
            lines = listOf(
                stringResource(R.string.offline_translator_step_models),
                stringResource(R.string.offline_translator_step_api),
                stringResource(R.string.offline_translator_step_port),
            ),
        )
        TextField(
            value = port,
            onValueChange = onPortChange,
            modifier = Modifier.fillMaxWidth(),
            enabled = !testing,
            label = stringResource(R.string.offline_translator_port_label),
            supportingText = stringResource(
                if (portInvalid) {
                    R.string.offline_translator_invalid_port
                } else {
                    R.string.offline_translator_port_supporting
                },
            ),
            isError = portInvalid,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        )
        status?.let {
            ProviderSetupStatusPanel(
                status = it,
                testingLabel = stringResource(MR.strings.translation_provider_status_testing),
                successLabel = stringResource(MR.strings.translation_provider_status_success),
            )
        }
        if (status is ProviderSetupStatus.Success) {
            Button(
                label = stringResource(MR.strings.action_done),
                onClick = onDone,
                modifier = Modifier.fillMaxWidth(),
            )
        } else {
            Button(
                label = stringResource(R.string.offline_translator_save_and_test),
                onClick = onTest,
                modifier = Modifier.fillMaxWidth(),
                enabled = !testing,
            )
        }
        Button(
            label = stringResource(R.string.offline_translator_open_app),
            onClick = onOpenProvider,
            modifier = Modifier.fillMaxWidth(),
            style = ButtonStyle.Tonal,
            enabled = !testing,
        )
    }
}

@Preview(name = "Offline setup states", showBackground = true)
@Preview(name = "Offline setup large font", showBackground = true, fontScale = 2f, heightDp = 1000)
@Composable
private fun OfflineTranslatorSetupPreview(
    @PreviewParameter(OfflineSetupPreviewStateProvider::class) status: ProviderSetupStatus?,
) {
    KatariPreviewTheme {
        OfflineTranslatorSetupScreen(
            port = "5000",
            portInvalid = false,
            status = status,
            testing = status == ProviderSetupStatus.Testing,
            onPortChange = {},
            onTest = {},
            onOpenProvider = {},
            onBack = {},
            onDone = {},
        )
    }
}

private class OfflineSetupPreviewStateProvider : PreviewParameterProvider<ProviderSetupStatus?> {
    override val values = sequenceOf(
        null,
        ProviderSetupStatus.Testing,
        ProviderSetupStatus.Success("Ready to use"),
        ProviderSetupStatus.Failure("Action required", "Enable the localhost API and download language models."),
    )
}
