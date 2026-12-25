package eu.kanade.presentation.more.settings.screen.translation.state

import app.katari.translation.api.engine.KnownTranslationEngine
import app.katari.translation.api.engine.TranslationEngineId
import app.katari.translation.api.engine.TranslationEngineInspection
import app.katari.translation.api.engine.translationEngineName

/** The engine the profile translates with, as far as this device has it. */
sealed interface TranslationEngineChoice {
    data object Checking : TranslationEngineChoice

    data object None : TranslationEngineChoice

    data class Here(val engine: KnownTranslationEngine) : TranslationEngineChoice

    /** Chosen on a device with other engines, such as in a phone's backup restored on a computer. */
    data class NotHere(val id: TranslationEngineId, val engineName: String) : TranslationEngineChoice
}

val TranslationEngineChoice.id: TranslationEngineId?
    get() = when (this) {
        TranslationEngineChoice.Checking, TranslationEngineChoice.None -> null
        is TranslationEngineChoice.Here -> engine.id
        is TranslationEngineChoice.NotHere -> id
    }

internal fun TranslationEngineInspection.choice(): TranslationEngineChoice {
    if (!selectionResolved) return TranslationEngineChoice.Checking
    val selected = selectedEngine ?: return TranslationEngineChoice.None
    val known = engines.map { it.engine }
    return known.firstOrNull { it.id == selected }?.let(TranslationEngineChoice::Here)
        ?: TranslationEngineChoice.NotHere(selected, translationEngineName(selected, known))
}
