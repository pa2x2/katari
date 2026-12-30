package app.katari.translation.api.provider

import app.katari.translation.api.engine.TranslationProviderId
import dev.icerock.moko.resources.StringResource

data class TranslationProviderPresentation(
    val providerId: TranslationProviderId,
    val providerName: String,
    val engineName: String,
    val invocationPolicy: TranslationInvocationPolicy,
    val outputMode: TranslationProviderOutputMode = TranslationProviderOutputMode.InlineResult,
    val disclosure: TranslationProviderDisclosure? = null,
    val resultAttribution: TranslationResultAttribution? = null,
    val documentationUrl: String? = null,
) {
    init {
        require(providerName.isNotBlank())
        require(engineName.isNotBlank())
    }
}

enum class TranslationProviderOutputMode {
    InlineResult,
    ProviderSurface,
}

sealed interface TranslationInvocationPolicy {
    data object Immediate : TranslationInvocationPolicy

    data class ExplicitAction(
        val label: String,
    ) : TranslationInvocationPolicy {
        init {
            require(label.isNotBlank())
        }
    }
}

data class TranslationProviderDisclosure(
    val message: StringResource,
    val documentationUrl: String? = null,
)

data class TranslationResultAttribution(
    val label: String,
) {
    init {
        require(label.isNotBlank())
    }
}
