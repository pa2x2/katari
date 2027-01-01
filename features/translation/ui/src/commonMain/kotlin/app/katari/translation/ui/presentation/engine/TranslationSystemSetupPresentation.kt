package app.katari.translation.ui.presentation.engine

import androidx.compose.runtime.Composable
import app.katari.language.api.name.displayName
import app.katari.platform.presentation.platformPresentation
import app.katari.translation.api.preparation.TranslationSystemSetupReason
import dev.icerock.moko.resources.StringResource
import tachiyomi.i18n.MR
import tachiyomi.i18n.action_add
import tachiyomi.i18n.action_set_up
import tachiyomi.i18n.text.joinToNames
import tachiyomi.i18n.translation_engine_needs_languages
import tachiyomi.i18n.translation_service_disabled
import tachiyomi.presentation.core.i18n.stringResource

/** What the system's translator, [engineName], needs from its own settings, the same wherever something is translated. */
@Composable
fun TranslationSystemSetupReason.message(engineName: String): String = when (this) {
    TranslationSystemSetupReason.ServiceDisabled -> stringResource(MR.strings.translation_service_disabled)
    is TranslationSystemSetupReason.LanguageModelsRequired ->
        stringResource(MR.strings.translation_engine_needs_languages, engineName, languageNames())
    is TranslationSystemSetupReason.ProviderActionRequired -> stringResource(description)
}

/** What to do once the system's settings have opened, as they don't lead there themselves. */
@Composable
fun TranslationSystemSetupReason.hint(): String? = when (this) {
    is TranslationSystemSetupReason.LanguageModelsRequired ->
        platformPresentation.addTranslationLanguageHint?.let { stringResource(it, languageNames()) }
    TranslationSystemSetupReason.ServiceDisabled,
    is TranslationSystemSetupReason.ProviderActionRequired,
    -> null
}

/** Names the button that opens the system's settings. */
val TranslationSystemSetupReason.actionLabel: StringResource
    get() = when (this) {
        is TranslationSystemSetupReason.LanguageModelsRequired -> MR.strings.action_add
        TranslationSystemSetupReason.ServiceDisabled,
        is TranslationSystemSetupReason.ProviderActionRequired,
        -> MR.strings.action_set_up
    }

@Composable
private fun TranslationSystemSetupReason.LanguageModelsRequired.languageNames(): String =
    languages.map { it.displayName() }.joinToNames()
