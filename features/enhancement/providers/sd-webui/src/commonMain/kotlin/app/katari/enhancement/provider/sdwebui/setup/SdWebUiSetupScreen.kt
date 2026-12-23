package app.katari.enhancement.provider.sdwebui.setup

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Dns
import app.katari.translation.provider.server.setup.ProviderSetupScreen
import app.katari.translation.provider.server.setup.ServerSetupRoute
import app.katari.translation.provider.server.setup.ServerSetupTexts
import app.katari.translation.provider.server.setup.components.ProviderSetupStatus
import dev.zacsweers.metrox.viewmodel.metroViewModel
import tachiyomi.i18n.MR
import tachiyomi.i18n.sd_webui_connection_failed
import tachiyomi.i18n.sd_webui_setup_description
import tachiyomi.i18n.sd_webui_setup_title
import tachiyomi.i18n.sd_webui_sign_in
import tachiyomi.i18n.translation_provider_status_failure
import tachiyomi.presentation.core.i18n.stringResource

/** Where the user connects Katari to a computer running Stable Diffusion WebUI, whose upscalers then enhance pages. */
class SdWebUiSetupScreen : ProviderSetupScreen() {
    @Composable
    override fun Setup(onClose: () -> Unit) {
        val model = metroViewModel<SdWebUiSetupViewModel>()
        ServerSetupRoute(
            initialEndpoint = model.initialEndpoint,
            initialApiKey = model.initialSignIn,
            coordinator = model.coordinator,
            texts = ServerSetupTexts(
                title = stringResource(MR.strings.sd_webui_setup_title),
                description = stringResource(MR.strings.sd_webui_setup_description),
                apiKeyLabel = stringResource(MR.strings.sd_webui_sign_in),
                failure = {
                    ProviderSetupStatus.Failure(
                        heading = stringResource(MR.strings.translation_provider_status_failure),
                        message = stringResource(MR.strings.sd_webui_connection_failed),
                    )
                },
            ),
            securityDescription = stringResource(model.keyStorage),
            artwork = rememberVectorPainter(MaterialSymbols.Rounded.Dns),
            onBack = onClose,
            onDone = onClose,
        )
    }
}
