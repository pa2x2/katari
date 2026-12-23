package app.katari.translation.provider.server.setup

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Translate
import app.katari.icons.materialsymbols.rounded.Visibility
import app.katari.icons.materialsymbols.rounded.VisibilityOff
import app.katari.presentation.kit.button.Button
import app.katari.presentation.kit.button.IconButton
import app.katari.presentation.kit.chip.FilterChip
import app.katari.presentation.kit.field.SecureTextField
import app.katari.presentation.kit.field.TextField
import app.katari.presentation.kit.theme.KatariPreviewTheme
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.translation.api.engine.TranslationEngineProblem
import app.katari.translation.provider.server.ServerEndpointPolicy
import app.katari.translation.provider.server.setup.components.ProviderInformationCard
import app.katari.translation.provider.server.setup.components.ProviderSetupHeader
import app.katari.translation.provider.server.setup.components.ProviderSetupScaffold
import app.katari.translation.provider.server.setup.components.ProviderSetupStatus
import app.katari.translation.provider.server.setup.components.ProviderSetupStatusPanel
import kotlinx.coroutines.launch
import tachiyomi.i18n.MR
import tachiyomi.i18n.action_done
import tachiyomi.i18n.server_connection_endpoint
import tachiyomi.i18n.server_connection_invalid_endpoint
import tachiyomi.i18n.server_connection_ready
import tachiyomi.i18n.server_connection_save_and_test
import tachiyomi.i18n.server_connection_save_failed
import tachiyomi.i18n.server_connection_security_title
import tachiyomi.i18n.translation_provider_hide_api_key
import tachiyomi.i18n.translation_provider_show_api_key
import tachiyomi.i18n.translation_provider_status_failure
import tachiyomi.i18n.translation_provider_status_success
import tachiyomi.i18n.translation_provider_status_testing
import tachiyomi.presentation.core.i18n.stringResource

/**
 * What a provider's server setup screen says about that provider.
 *
 * @property failure says what the test found wrong.
 */
data class ServerSetupTexts(
    val title: String,
    val description: String,
    val apiKeyLabel: String,
    val failure: @Composable (ServerSetupResult.Unusable) -> ProviderSetupStatus.Failure,
)

/** A well-known endpoint the user can fill in with one tap. */
data class ServerEndpointSuggestion(
    val label: String,
    val endpoint: String,
)

/**
 * Lets the user enter a server endpoint and API key, then saves and tests them through [coordinator].
 * [securityDescription] tells where the key is kept.
 */
@Composable
fun ServerSetupRoute(
    initialEndpoint: String,
    initialApiKey: String,
    coordinator: ServerSetupCoordinator,
    texts: ServerSetupTexts,
    securityDescription: String,
    artwork: Painter,
    onBack: () -> Unit,
    onDone: () -> Unit,
    endpointSuggestions: List<ServerEndpointSuggestion> = emptyList(),
) {
    var endpoint by rememberSaveable { mutableStateOf(initialEndpoint) }
    var apiKey by rememberSaveable { mutableStateOf(initialApiKey) }
    var endpointInvalid by rememberSaveable { mutableStateOf(false) }
    var testing by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<ServerSetupResult?>(null) }
    val scope = rememberCoroutineScope()

    fun test() {
        testing = true
        scope.launch {
            result = coordinator.saveAndTest(endpoint, apiKey)
            endpointInvalid = result == ServerSetupResult.InvalidEndpoint
            testing = false
        }
    }

    // The connection is refused at once while Android is only now asking for the access, so what the test found is out
    // of date when the user comes back from that question, or from the app's permissions.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        if ((result as? ServerSetupResult.Unusable)?.problem == TranslationEngineProblem.LocalNetworkDenied) test()
    }

    ServerSetupScreen(
        texts = texts,
        securityDescription = securityDescription,
        artwork = artwork,
        endpointSuggestions = endpointSuggestions,
        endpoint = endpoint,
        apiKey = apiKey,
        endpointInvalid = endpointInvalid,
        status = if (testing) ProviderSetupStatus.Testing else result?.status(texts),
        testing = testing,
        onEndpointChange = {
            endpoint = it
            endpointInvalid = false
            result = null
        },
        onApiKeyChange = {
            apiKey = it
            result = null
        },
        onTest = {
            if (ServerEndpointPolicy.validate(endpoint) == null) {
                endpointInvalid = true
                return@ServerSetupScreen
            }
            test()
        },
        onBack = onBack,
        onDone = onDone,
    )
}

/** Null for an address that can't be a server's, which its field says. */
@Composable
private fun ServerSetupResult.status(texts: ServerSetupTexts): ProviderSetupStatus? = when (this) {
    ServerSetupResult.InvalidEndpoint -> null
    ServerSetupResult.Ready -> ProviderSetupStatus.Success(stringResource(MR.strings.server_connection_ready))
    is ServerSetupResult.Unusable -> texts.failure(this)
    ServerSetupResult.SaveFailed -> ProviderSetupStatus.Failure(
        stringResource(MR.strings.translation_provider_status_failure),
        stringResource(MR.strings.server_connection_save_failed),
    )
}

@Composable
private fun ServerSetupScreen(
    texts: ServerSetupTexts,
    securityDescription: String,
    artwork: Painter,
    endpointSuggestions: List<ServerEndpointSuggestion>,
    endpoint: String,
    apiKey: String,
    endpointInvalid: Boolean,
    status: ProviderSetupStatus?,
    testing: Boolean,
    onEndpointChange: (String) -> Unit,
    onApiKeyChange: (String) -> Unit,
    onTest: () -> Unit,
    onBack: () -> Unit,
    onDone: () -> Unit,
) {
    var apiKeyVisible by rememberSaveable { mutableStateOf(false) }
    ProviderSetupScaffold(title = texts.title, onBack = onBack) {
        ProviderSetupHeader(
            artwork = artwork,
            title = texts.title,
            description = texts.description,
        )
        ProviderInformationCard(
            title = stringResource(MR.strings.server_connection_security_title),
            lines = listOf(securityDescription),
        )
        TextField(
            state = rememberSyncedTextFieldState(endpoint, onEndpointChange),
            modifier = Modifier.fillMaxWidth(),
            enabled = !testing,
            label = stringResource(MR.strings.server_connection_endpoint),
            supportingText = stringResource(MR.strings.server_connection_invalid_endpoint).takeIf { endpointInvalid },
            isError = endpointInvalid,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
        )
        if (endpointSuggestions.isNotEmpty()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(KatariTheme.spacing.s)) {
                endpointSuggestions.forEach { suggestion ->
                    FilterChip(
                        label = suggestion.label,
                        selected = ServerEndpointPolicy.validate(endpoint)?.toString() == suggestion.endpoint,
                        onClick = { onEndpointChange(suggestion.endpoint) },
                        enabled = !testing,
                    )
                }
            }
        }
        SecureTextField(
            state = rememberSyncedTextFieldState(apiKey, onApiKeyChange),
            modifier = Modifier.fillMaxWidth(),
            enabled = !testing,
            label = texts.apiKeyLabel,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            revealed = apiKeyVisible,
            trailingIcon = {
                IconButton(
                    icon = if (apiKeyVisible) {
                        MaterialSymbols.Rounded.VisibilityOff
                    } else {
                        MaterialSymbols.Rounded.Visibility
                    },
                    contentDescription = stringResource(
                        if (apiKeyVisible) {
                            MR.strings.translation_provider_hide_api_key
                        } else {
                            MR.strings.translation_provider_show_api_key
                        },
                    ),
                    onClick = { apiKeyVisible = !apiKeyVisible },
                    enabled = !testing,
                )
            },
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
                label = stringResource(MR.strings.server_connection_save_and_test),
                onClick = onTest,
                modifier = Modifier.fillMaxWidth(),
                enabled = !testing,
            )
        }
    }
}

/** Bridges a hoisted [String] value with a state-based text field, preserving external updates. */
@Composable
private fun rememberSyncedTextFieldState(
    text: String,
    onTextChange: (String) -> Unit,
): TextFieldState {
    val state = rememberTextFieldState(text)
    val currentText by rememberUpdatedState(text)
    val currentOnTextChange by rememberUpdatedState(onTextChange)
    LaunchedEffect(text) {
        if (state.text.toString() != text) {
            state.edit { replace(0, length, text) }
        }
    }
    LaunchedEffect(state) {
        snapshotFlow { state.text.toString() }.collect {
            if (it != currentText) currentOnTextChange(it)
        }
    }
    return state
}

@Preview(name = "Server setup states", showBackground = true)
@Composable
private fun ServerSetupPreview(
    @PreviewParameter(ServerSetupPreviewStateProvider::class) status: ProviderSetupStatus?,
) {
    KatariPreviewTheme {
        ServerSetupScreen(
            texts = ServerSetupTexts(
                title = "Translation server setup",
                description = "Translation through a server you choose.",
                apiKeyLabel = "API key (optional)",
                failure = { it.status("LibreTranslate") },
            ),
            securityDescription = "HTTPS is required outside your local network. Keys and passwords are kept safe.",
            artwork = rememberVectorPainter(MaterialSymbols.Rounded.Translate),
            endpointSuggestions = listOf(ServerEndpointSuggestion("Example", "https://translate.example/")),
            endpoint = "https://translate.example/",
            apiKey = "private-key",
            endpointInvalid = false,
            status = status,
            testing = status == ProviderSetupStatus.Testing,
            onEndpointChange = {},
            onApiKeyChange = {},
            onTest = {},
            onBack = {},
            onDone = {},
        )
    }
}

private class ServerSetupPreviewStateProvider : PreviewParameterProvider<ProviderSetupStatus?> {
    override val values = sequenceOf(
        null,
        ProviderSetupStatus.Testing,
        ProviderSetupStatus.Success("Ready to use"),
        ProviderSetupStatus.Failure("Couldn't reach translate.example", "Check the address, or try again later."),
    )
}
