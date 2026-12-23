package app.katari.translation.provider.libretranslate.offline

import android.content.Context
import android.content.Intent
import app.katari.translation.api.host.TranslationSetupDestination
import app.katari.translation.api.model.TranslationModelId
import app.katari.translation.api.model.TranslationModelOperationResult
import app.katari.translation.api.provider.TranslationProviderDisclosure
import app.katari.translation.provider.libretranslate.offline.setup.OfflineTranslatorSetupActivity
import app.katari.translation.spi.setup.TranslationEngineSetup
import app.katari.translation.spi.setup.TranslationSetupResult

internal class OfflineTranslatorSetup(
    private val context: Context,
    private val application: OfflineTranslatorApp,
    private val settings: OfflineTranslatorSettings,
    private val openInAppSetup: () -> Boolean = {
        runCatching {
            context.startActivity(
                // A new task alone would open in the small window of a video playing in picture-in-picture
                Intent(context, OfflineTranslatorSetupActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NEW_DOCUMENT),
            )
        }.isSuccess
    },
) : TranslationEngineSetup {
    override val engine = OfflineTranslatorEngine.ENGINE_ID
    override val supportsSetup = true

    override suspend fun acknowledge(disclosure: TranslationProviderDisclosure) {
        require(disclosure == OfflineTranslatorEngine.DISCLOSURE) {
            "Offline Translator cannot acknowledge another provider's disclosure"
        }
        settings.disclosureAccepted = true
    }

    override suspend fun openSetup(): TranslationSetupResult {
        val destination = if (application.isInstalled()) {
            TranslationSetupDestination.InApp
        } else {
            TranslationSetupDestination.External
        }
        val opened = when (destination) {
            TranslationSetupDestination.InApp -> openInAppSetup()
            TranslationSetupDestination.External -> application.openInstallationPage()
        }
        return if (opened) {
            TranslationSetupResult.Opened(destination)
        } else {
            TranslationSetupResult.SettingsUnavailable
        }
    }

    override suspend fun downloadModels(
        models: Set<TranslationModelId>,
        allowMeteredNetwork: Boolean,
    ): TranslationModelOperationResult {
        val _ = application.open()
        return TranslationModelOperationResult.Failed(
            "Offline Translator manages language models in its own settings",
        )
    }
}
