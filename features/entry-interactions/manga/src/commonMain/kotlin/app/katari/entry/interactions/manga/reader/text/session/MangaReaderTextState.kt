package app.katari.entry.interactions.manga.reader.text.session

import app.katari.entry.interactions.manga.reader.text.translation.MangaPageTranslationIssue
import app.katari.entry.interactions.manga.reader.text.translation.needsSetup
import app.katari.entry.interactions.manga.translation.artifact.MangaChapterTranslationSetup
import app.katari.language.api.tag.LanguageTag
import app.katari.model.artifacts.api.descriptor.ModelArtifactDescriptor
import app.katari.model.image.ImageRect
import app.katari.text.recognition.api.result.TextRecognitionResult
import dev.icerock.moko.resources.StringResource
import dev.icerock.moko.resources.desc.StringDesc
import eu.kanade.tachiyomi.ui.reader.model.ReaderPage

/**
 * Text features of one reader session.
 *
 * [pages] is keyed by page identity: a reloaded chapter produces new page objects and starts over.
 */
internal data class MangaReaderTextState(
    val active: Boolean = false,
    /** The language pages are read in, once known. */
    val language: LanguageTag? = null,
    /** The language the source declares for its content; null for sources in several languages. */
    val declaredLanguage: LanguageTag? = null,
    /** Whether [language] was chosen for the series rather than taken from the source. */
    val languageKept: Boolean = false,
    val blocker: MangaReaderTextBlocker? = null,
    val visiblePages: List<ReaderPage> = emptyList(),
    val pages: Map<ReaderPage, MangaPageTextStatus> = emptyMap(),
    val highlighted: MangaPageTextHighlight? = null,
    /** Whether recognized text is translated and drawn over the page, rather than translated when tapped. */
    val overlay: Boolean = false,
    /** Temporarily reveals the original text under the drawn translations. */
    val showOriginal: Boolean = false,
    val overlays: Map<ReaderPage, List<MangaPageTextOverlay>> = emptyMap(),
    val translating: Set<ReaderPage> = emptySet(),
    val translationIssue: MangaPageTranslationIssue? = null,
    /** What produced the stored translations pages are drawn from. */
    val storedSetups: Map<ReaderPage, MangaChapterTranslationSetup> = emptyMap(),
) {
    /** What produced the stored translation of the pages on screen, when they are drawn from one. */
    val storedSetup: MangaChapterTranslationSetup?
        get() = visiblePages.firstNotNullOfOrNull(storedSetups::get)

    /** Whether something the person can settle keeps the pages from being read or translated. */
    val needsSetup: Boolean
        get() = blocker?.needsSetup ?: (overlay && translationIssue?.needsSetup == true)

    /** What the reader should tell the user about the pages on screen. */
    val progress: MangaReaderTextProgress
        get() {
            blocker?.let { return MangaReaderTextProgress.Blocked(it) }
            if (overlay) translationIssue?.let { return MangaReaderTextProgress.TranslationUnavailable(it) }
            val statuses = visiblePages.map { pages[it] }
            val recognized = statuses.filterIsInstance<MangaPageTextStatus.Recognized>()
            return when {
                statuses.any { it == MangaPageTextStatus.Recognizing } -> MangaReaderTextProgress.Recognizing
                overlay && visiblePages.any { it in translating } -> MangaReaderTextProgress.Translating
                statuses.any { it is MangaPageTextStatus.Failed } -> MangaReaderTextProgress.Failed(
                    statuses.filterIsInstance<MangaPageTextStatus.Failed>().first().message,
                )
                recognized.any { it.result.regions.isNotEmpty() } -> MangaReaderTextProgress.Ready
                recognized.isNotEmpty() && recognized.size == statuses.size -> MangaReaderTextProgress.NoText
                else -> MangaReaderTextProgress.Waiting
            }
        }
}

internal sealed interface MangaReaderTextProgress {
    data class Blocked(val blocker: MangaReaderTextBlocker) : MangaReaderTextProgress

    /** No visible page has a displayed image to recognize yet. */
    data object Waiting : MangaReaderTextProgress

    data object Recognizing : MangaReaderTextProgress

    data object Translating : MangaReaderTextProgress

    /** Pages are recognized, but translations cannot be drawn on them. */
    data class TranslationUnavailable(val issue: MangaPageTranslationIssue) : MangaReaderTextProgress

    data object Ready : MangaReaderTextProgress

    data object NoText : MangaReaderTextProgress

    data class Failed(val message: String?) : MangaReaderTextProgress
}

/** What keeps pages from being recognized; [needsSetup] when the user can resolve it. */
internal sealed interface MangaReaderTextBlocker {
    val needsSetup: Boolean

    /** The manga does not declare one language; the user chooses which one its text is in. */
    data object LanguageRequired : MangaReaderTextBlocker {
        override val needsSetup = true
    }

    /** Recognition needs [models]; nothing downloads until the user approves them. */
    data class ModelsRequired(val models: List<ModelArtifactDescriptor>) : MangaReaderTextBlocker {
        override val needsSetup = true
    }

    /**
     * The platform (for example Google Play services) must download the recognition data [description] names; it does so
     * only after the user approves.
     */
    data class PlatformModelsRequired(val description: StringResource) : MangaReaderTextBlocker {
        override val needsSetup = true
    }

    /** The profile has no usable pipeline for [language]; it is chosen in settings. */
    data class PipelineChoiceRequired(val language: LanguageTag) : MangaReaderTextBlocker {
        override val needsSetup = true
    }

    data class UnsupportedLanguage(val language: LanguageTag) : MangaReaderTextBlocker {
        override val needsSetup = false
    }

    data class Unavailable(val reason: StringDesc) : MangaReaderTextBlocker {
        override val needsSetup = false
    }
}

internal sealed interface MangaPageTextStatus {
    data object Recognizing : MangaPageTextStatus

    data class Recognized(val result: TextRecognitionResult) : MangaPageTextStatus

    data class Failed(val message: String?) : MangaPageTextStatus
}

/**
 * A translation to draw over recognized text.
 *
 * @property source the recognized region the translation replaces.
 * @property area where the translation is drawn: the text and, inside a speech bubble, room around it.
 * @property background the color the original text is printed on, used to cover it.
 */
internal data class MangaPageTextOverlay(
    val source: ImageRect,
    val area: ImageRect,
    val text: String,
    val background: Int,
)

internal data class MangaPageTextHighlight(
    val page: ReaderPage,
    val bounds: ImageRect,
)
