package app.katari.translation.api.result

import app.katari.translation.api.engine.TranslationEngineFailure
import app.katari.translation.api.preparation.TranslationRequirement

/** Progress of a [app.katari.translation.api.request.TranslationBatch]; every segment is reported at most once. */
sealed interface TranslationBatchUpdate {
    /** The segment at [index] of the batch was translated. */
    data class Translated(
        val index: Int,
        val text: String,
    ) : TranslationBatchUpdate {
        init {
            require(text.isNotBlank())
        }
    }

    /** The segment at [index] could not be translated; the others still can be. */
    data class Failed(
        val index: Int,
    ) : TranslationBatchUpdate

    /**
     * The engine failed to translate, for the reason in [failure]. Segments not reported by now stay
     * untranslated and the batch ends here; unlike after [Blocked], translating it again later may succeed as it is.
     */
    data class EngineFailed(
        val failure: TranslationEngineFailure,
    ) : TranslationBatchUpdate

    /** Nothing more is translated until the user resolves [requirement]; the batch ends here. */
    data class Blocked(
        val requirement: TranslationRequirement,
    ) : TranslationBatchUpdate
}
