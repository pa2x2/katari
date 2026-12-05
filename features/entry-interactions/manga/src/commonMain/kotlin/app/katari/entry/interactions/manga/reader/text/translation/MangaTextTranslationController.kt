package app.katari.entry.interactions.manga.reader.text.translation

import app.katari.language.api.identification.TextLanguageResolutionContext
import app.katari.language.api.tag.LanguageTag
import app.katari.translation.api.TranslationFeature
import app.katari.translation.api.host.TranslationHostActions
import app.katari.translation.ui.session.TranslationSelectionAnchor
import app.katari.translation.ui.session.TranslationSessionHostCoordinator
import app.katari.translation.ui.session.TranslationSessionState
import app.katari.translation.ui.session.language.TranslationLanguageStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Translates recognized page text through the shared translation session.
 *
 * The recognition language is known, so it is passed as the source language instead of being guessed from short
 * bubble text; the rest of the page serves as context.
 */
internal class MangaTextTranslationController(
    feature: TranslationFeature,
    hostActions: TranslationHostActions,
    scope: CoroutineScope,
    languageStore: TranslationLanguageStore,
) : AutoCloseable {
    val hostCoordinator = TranslationSessionHostCoordinator(
        feature = feature,
        hostActions = hostActions,
        scope = scope,
        selectionSettleDelayMillis = 0,
        languageStore = languageStore,
    )

    /** The page language kept for the series; null follows the language the source declares. */
    val pageLanguage: Flow<LanguageTag?> = hostCoordinator.languages.choices.map { it.source }

    /**
     * Keeps [language] as the series' page language, or follows the language the source declares again when it is null.
     * A translation of text read in the old language is closed.
     */
    fun choosePageLanguage(language: LanguageTag?) {
        dismiss()
        val _ = hostCoordinator.languages.selectSource(language)
    }

    /** The name of the engine page translations use: the one chosen in this session, else the profile's. */
    fun pageEngineName(): String? {
        val engine = hostCoordinator.languages.choices.value.engine ?: hostCoordinator.profileSelectedEngine
        return hostCoordinator.engineStates.value.firstOrNull { it.engine.id == engine }?.engine?.engineName
    }

    fun translate(
        text: String,
        language: LanguageTag,
        pageText: String,
        anchor: TranslationSelectionAnchor?,
    ) {
        hostCoordinator.submit(
            text = text,
            languageContext = TextLanguageResolutionContext(
                surroundingText = pageText.takeIf(String::isNotBlank),
                declaredLanguages = listOf(language),
            ),
            anchor = anchor,
            knownSource = language,
        )
    }

    fun updateAnchor(anchor: TranslationSelectionAnchor?) = hostCoordinator.controller.updateAnchor(anchor)

    val isActive: Boolean
        get() = hostCoordinator.controller.state.value is TranslationSessionState.Active

    fun dismiss() = hostCoordinator.controller.dismiss()

    fun onResume() = hostCoordinator.onResume()

    override fun close() = hostCoordinator.close()
}
