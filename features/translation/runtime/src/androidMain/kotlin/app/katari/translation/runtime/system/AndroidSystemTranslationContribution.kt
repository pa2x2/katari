package app.katari.translation.runtime.system

import android.app.Application
import app.katari.translation.spi.contribution.TranslationEngineContribution

internal fun createAndroidSystemTranslationContribution(
    application: Application,
): TranslationEngineContribution {
    val engine = AndroidSystemTranslationEngine(
        DefaultAndroidSystemTranslationPlatform(
            bridge = createAndroidTranslationManagerBridge(application),
        ),
    )
    return TranslationEngineContribution(
        engine = engine,
        setup = engine,
        order = ANDROID_SYSTEM_ENGINE_ORDER,
    )
}

private const val ANDROID_SYSTEM_ENGINE_ORDER = -1_000
