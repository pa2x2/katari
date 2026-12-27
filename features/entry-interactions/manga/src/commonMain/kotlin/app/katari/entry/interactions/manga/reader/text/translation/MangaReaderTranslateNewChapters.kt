package app.katari.entry.interactions.manga.reader.text.translation

import androidx.compose.runtime.Composable
import app.katari.entry.interactions.newchapters.EntryNewChapterAction
import app.katari.entry.interactions.newchapters.EntryNewChapterWork
import app.katari.entry.interactions.newchapters.EntryNewChaptersFeature
import app.katari.entry.interactions.translate.EntryTranslateFeature
import app.katari.entry.translation.ui.newchapters.NewChapterTranslationSetup
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.library.model.EntryRuleMode

/**
 * The series' "Translate new chapters" choice as the reader's languages sheet shows it, and the offer to translate the
 * chapters that were downloaded before it was set to always.
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal class MangaReaderTranslateNewChapters(
    private val scope: CoroutineScope,
    private val series: StateFlow<Entry?>,
    private val newChapters: EntryNewChaptersFeature,
    private val translate: EntryTranslateFeature,
    private val setup: NewChapterTranslationSetup,
) {
    /** Null when the series' chapters cannot be translated in the background. */
    val choice: StateFlow<EntryNewChapterWork?> = series
        .filterNotNull()
        .distinctUntilChangedBy(Entry::id)
        .flatMapLatest { entry ->
            if (translate.isApplicable(entry.type, entry.source)) {
                newChapters.observe(entry).map { chapters ->
                    chapters?.work?.firstOrNull { it.kind == EntryTranslateFeature.KIND }
                }
            } else {
                flowOf(null)
            }
        }
        .stateIn(scope, SharingStarted.Eagerly, null)

    private val offered = MutableStateFlow<Offer?>(null)

    /** Downloaded chapters that are not translated, offered once the choice is set to always and they can be. */
    val offer: StateFlow<Offer?> = offered.asStateFlow()

    private val downloadSet = Channel<Unit>(Channel.CONFLATED)

    /** Emits when setting always also set the series' new chapters to download, which the sheet says. */
    val downloadSetToAlways: Flow<Unit> = downloadSet.receiveAsFlow()

    /** Whether the series is set to always but translation still needs something, which [openSetup] lists. */
    val setupMissing: StateFlow<Boolean> = setup.missing

    /** Emits when something [openSetup] listed is settled, which the pages on screen may have waited for too. */
    val setupFixes: Flow<Unit> = setup.fixes

    init {
        scope.launch {
            choice.collect { choice ->
                setup.watch(listOfNotNull(series.value.takeIf { choice?.mode == EntryRuleMode.ALWAYS }))
            }
        }
    }

    fun openSetup() {
        series.value?.let { setup.open(listOf(it)) }
    }

    @Composable
    fun Overlay() = setup.Overlay()

    fun setMode(mode: EntryRuleMode) {
        val entry = series.value ?: return
        scope.launch {
            val set = newChapters.setMode(listOf(entry), EntryNewChapterAction.Work(EntryTranslateFeature.KIND), mode)
            if (set.isNotEmpty()) downloadSet.trySend(Unit)
            offered.value = if (mode == EntryRuleMode.ALWAYS && setup.settle(listOf(entry))) {
                translate.undoneDownloads(entry).takeIf { it.isNotEmpty() }?.let { Offer(entry, it) }
            } else {
                null
            }
        }
    }

    fun acceptOffer() {
        val offer = offered.value ?: return
        offered.value = null
        scope.launch { translate.enqueueWithCurrentSettings(offer.entry, offer.chapters) }
    }

    fun declineOffer() {
        offered.value = null
    }

    class Offer(val entry: Entry, val chapters: List<EntryChapter>)
}
