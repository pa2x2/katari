package app.katari.entry.translation.ui.newchapters

import androidx.compose.runtime.Composable
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import app.katari.entry.interactions.translate.EntryTranslatePreparation
import app.katari.entry.interactions.translate.EntryTranslateRequirement
import app.katari.entry.translation.ui.setup.EntryTranslateGroup
import app.katari.entry.translation.ui.setup.EntryTranslatePreparations
import app.katari.entry.translation.ui.setup.EntryTranslateSetupController
import app.katari.entry.translation.ui.setup.EntryTranslateSetupPurpose
import app.katari.entry.translation.ui.setup.passesByItself
import app.katari.translation.api.preparation.TranslationPreparation
import app.katari.translation.api.preparation.TranslationTargetChoiceReason
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.toSet
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.repository.EntryChapterRepository

/**
 * What translating the new chapters of some entries still needs, on the screen that shows its [Overlay], where it is
 * looked at again each time the person returns.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class NewChapterTranslationSetup private constructor(
    private val scope: CoroutineScope,
    private val controller: EntryTranslateSetupController,
    private val chapters: EntryChapterRepository,
) {
    @Inject
    class Factory(
        private val controllers: EntryTranslateSetupController.Factory,
        private val chapters: EntryChapterRepository,
    ) {
        fun create(scope: CoroutineScope) =
            NewChapterTranslationSetup(scope, controllers.create(scope), chapters)
    }

    private val watched = MutableStateFlow<List<Entry>>(emptyList())
    private val looks = MutableStateFlow(0)

    /** Whether something is missing for the entries last given to [watch]. */
    val missing: StateFlow<Boolean> = combine(
        watched,
        looks,
        controller.fixes.onStart { emit(Unit) },
    ) { entries, _, _ -> entries }
        .mapLatest { entries -> notSetUp(entries).firstOrNull() != null }
        .stateIn(scope, SharingStarted.Eagerly, false)

    /** Emits when a fix is through, which also settles it for chapters translated on the spot. */
    val fixes: SharedFlow<Unit> = controller.fixes

    /** Follows whether the new chapters of [entries], which are to be translated, can be. */
    fun watch(entries: List<Entry>) {
        watched.value = entries
    }

    /** Lists what is missing for [entries], if anything is; false when the person leaves something missing. */
    suspend fun settle(entries: List<Entry>): Boolean {
        val groups = notSetUp(entries).toSet()
        val settled = groups.isEmpty() ||
            controller.settle(groups, EntryTranslateSetupPurpose.TranslateNewChapters) != null
        look()
        return settled
    }

    fun open(entries: List<Entry>) {
        scope.launch { val _ = settle(entries) }
    }

    @Composable
    fun Overlay() {
        LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { look() }
        controller.Overlay()
    }

    private fun look() = looks.update { it + 1 }

    /** The [entries] whose new chapters can't be translated until the person does something about it. */
    private fun notSetUp(entries: List<Entry>): Flow<EntryTranslateGroup> = flow {
        val preparations = controller.preparations()
        entries.forEach { entry ->
            val (group, preparation) = entry.newChapters(preparations) ?: return@forEach
            if (preparation is EntryTranslatePreparation.Blocked) {
                // An engine out of reach says nothing about its setup, and would be waited for again for every entry
                if (preparation.requirements.any { it.passesByItself }) return@flow
                emit(group)
            }
        }
    }

    /**
     * What an entry's next chapters would be translated with, taking them to be in the language of its newest chapter
     * that isn't in the target language already. Null when it has none, so there is nothing to set up for it.
     */
    private suspend fun Entry.newChapters(
        preparations: EntryTranslatePreparations,
    ): Pair<EntryTranslateGroup, EntryTranslatePreparation>? =
        chapters.getChaptersByEntryIdAwait(id, leaveOutHidden = true)
            .sortedByDescending { it.dateUpload }
            .map { it.language }
            .distinct()
            .firstNotNullOfOrNull { language ->
                val group = EntryTranslateGroup(this, language)
                preparations.of(group)
                    ?.takeUnless { it.alreadyInTargetLanguage() }
                    ?.let { group to it }
            }
}

private fun EntryTranslatePreparation.alreadyInTargetLanguage(): Boolean =
    this is EntryTranslatePreparation.Blocked && requirements.any { requirement ->
        val target = (requirement as? EntryTranslateRequirement.Translation)?.requirement
            as? TranslationPreparation.TargetLanguageRequired
        target?.reason == TranslationTargetChoiceReason.SourceEqualsTarget
    }
