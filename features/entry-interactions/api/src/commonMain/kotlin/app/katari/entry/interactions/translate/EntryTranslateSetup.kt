package app.katari.entry.interactions.translate

import app.katari.language.api.tag.LanguageTag
import app.katari.text.recognition.api.pipeline.TextRecognitionPipeline
import app.katari.translation.api.engine.TranslationEngineId

/**
 * What a chapter is translated with. It is frozen when the chapter is queued, so changing settings afterwards does not
 * change queued or finished work.
 *
 * @property recognition the text recognition pipeline, for types whose text is recognized in images.
 */
data class EntryTranslateSetup(
    val contentLanguage: LanguageTag,
    val targetLanguage: LanguageTag,
    val engine: TranslationEngineId,
    val recognition: TextRecognitionPipeline? = null,
)
