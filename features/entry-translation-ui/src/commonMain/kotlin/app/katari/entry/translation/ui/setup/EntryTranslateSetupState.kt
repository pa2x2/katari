package app.katari.entry.translation.ui.setup

import app.katari.entry.interactions.translate.EntryTranslatePreparation
import app.katari.entry.interactions.translate.EntryTranslateRequirement
import app.katari.text.recognition.api.preparation.TextRecognitionPreparation
import app.katari.translation.api.engine.TranslationEngineId
import app.katari.translation.api.preparation.TranslationPreparation
import app.katari.translation.api.preparation.TranslationUnavailableReason
import app.katari.translation.ui.presentation.engine.TranslationEngineHelp
import app.katari.translation.ui.presentation.engine.help
import dev.icerock.moko.resources.StringResource
import tachiyomi.domain.entry.model.Entry
import tachiyomi.i18n.MR
import tachiyomi.i18n.action_translate
import tachiyomi.i18n.action_turn_on

/**
 * Chapters of one [entry] that state the same [language], and so are translated the same way: with [engine], chosen for
 * them alone, or with the profile's when it is null.
 */
data class EntryTranslateGroup(val entry: Entry, val language: String?, val engine: TranslationEngineId? = null)

/** What the person asked for that needs translation set up, which the sheet's button names. */
enum class EntryTranslateSetupPurpose(val confirmLabel: StringResource) {
    Translate(MR.strings.action_translate),
    TranslateNewChapters(MR.strings.action_turn_on),
}

/**
 * What each group still needs before its chapters can be translated. Each has its own languages, so each is prepared on
 * its own; [purpose] can go ahead once all of them are [ready].
 *
 * @property underWay the requirements a fix the person started is still settling, such as a model download.
 */
data class EntryTranslateSetupState(
    val purpose: EntryTranslateSetupPurpose,
    val preparations: Map<EntryTranslateGroup, EntryTranslatePreparation>,
    val underWay: Set<EntryTranslateRequirement> = emptySet(),
) {
    /** What is needed, once for all the entries that need the same. */
    val shown: List<Shown>
        get() = preparations.entries
            .groupBy({ (group, preparation) -> preparation to group.entry.takeIf { preparation.asksAboutEntry } }) {
                it.key.entry
            }
            .map { (need, entries) -> Shown(entries.distinct(), need.first) }

    data class Shown(val entries: List<Entry>, val preparation: EntryTranslatePreparation)

    val ready: Map<EntryTranslateGroup, EntryTranslatePreparation.Ready>?
        get() = preparations.ready()
}

/** Whether something missing is known only of each entry: the language of its pages. */
private val EntryTranslatePreparation.asksAboutEntry: Boolean
    get() = this is EntryTranslatePreparation.Blocked && requirements.any {
        (it as? EntryTranslateRequirement.Recognition)?.requirement is TextRecognitionPreparation.LanguageRequired
    }

/** Whether this is only an engine that can't be reached at the moment, which trying again later settles. */
internal val EntryTranslateRequirement.passesByItself: Boolean
    get() {
        val unavailable = (this as? EntryTranslateRequirement.Translation)?.requirement
            as? TranslationPreparation.Unavailable
        val reason = unavailable?.reason as? TranslationUnavailableReason.EngineUnavailable
        return reason?.failure?.problem?.help == TranslationEngineHelp.Retry
    }

internal fun Map<EntryTranslateGroup, EntryTranslatePreparation>.ready():
    Map<EntryTranslateGroup, EntryTranslatePreparation.Ready>? =
    mapValues { it.value as? EntryTranslatePreparation.Ready ?: return null }
