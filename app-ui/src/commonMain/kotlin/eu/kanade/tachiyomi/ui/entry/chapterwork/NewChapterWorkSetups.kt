package eu.kanade.tachiyomi.ui.entry.chapterwork

import androidx.compose.runtime.Composable
import app.katari.entry.interactions.chapterwork.EntryChapterWorkKind
import app.katari.entry.interactions.newchapters.EntryNewChapterAction
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.library.model.EntryRuleMode

/** What each kind of chapter work needs before it can work on new chapters, on a screen where that is chosen. */
class NewChapterWorkSetups(presentations: Collection<ChapterWorkPresentation>, scope: CoroutineScope) {
    private val setups: Map<EntryChapterWorkKind, NewChapterWorkSetup> = buildMap {
        presentations.forEach { kind -> kind.newChaptersSetup(scope)?.let { put(kind.feature.kind, it) } }
    }

    /** The kinds something is missing for, of the entries set to always get them. */
    val missing: StateFlow<Set<EntryChapterWorkKind>> =
        if (setups.isEmpty()) {
            flowOf(emptySet())
        } else {
            combine(setups.map { (kind, setup) -> setup.missing.map { missing -> kind.takeIf { missing } } }) { kinds ->
                kinds.filterNotNull().toSet()
            }
        }.stateIn(scope, SharingStarted.Eagerly, emptySet())

    /** Follows whether [kind] can work on the new chapters of [entries], when [mode] is that it always does. */
    fun watch(kind: EntryChapterWorkKind, entries: List<Entry>, mode: EntryRuleMode?) {
        setups[kind]?.watch(entries.takeIf { mode == EntryRuleMode.ALWAYS }.orEmpty())
    }

    /** Lists what is missing right after [action] was set to [mode] for [entries], if it now needs anything. */
    fun chosen(action: EntryNewChapterAction, mode: EntryRuleMode, entries: List<Entry>) {
        if (action is EntryNewChapterAction.Work && mode == EntryRuleMode.ALWAYS) open(action.kind, entries)
    }

    fun open(kind: EntryChapterWorkKind, entries: List<Entry>) {
        setups[kind]?.open(entries)
    }

    @Composable
    fun MissingRow(kind: EntryChapterWorkKind, onSetUp: () -> Unit) {
        setups[kind]?.MissingRow(onSetUp)
    }

    @Composable
    fun Overlay() {
        setups.values.forEach { it.Overlay() }
    }
}
