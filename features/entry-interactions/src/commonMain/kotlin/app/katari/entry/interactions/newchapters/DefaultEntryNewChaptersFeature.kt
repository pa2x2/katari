package app.katari.entry.interactions.newchapters

import app.katari.entry.interactions.chapterwork.EntryChapterWorkFeatures
import app.katari.entry.interactions.download.EntryAutomaticDownloadFeature
import app.katari.entry.interactions.download.EntryAutomaticDownloadPolicy
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onStart
import tachiyomi.domain.category.interactor.GetCategories
import tachiyomi.domain.download.service.DownloadPreferences
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.repository.EntryNewChapterModesRepository
import tachiyomi.domain.library.model.EntryRuleMode

internal class DefaultEntryNewChaptersFeature(
    private val automaticDownload: EntryAutomaticDownloadFeature,
    private val policy: EntryAutomaticDownloadPolicy,
    private val work: EntryChapterWorkFeatures,
    private val modes: EntryNewChapterModesRepository,
    private val getCategories: GetCategories,
    private val downloadPreferences: DownloadPreferences,
) : EntryNewChaptersFeature {

    override fun observe(entry: Entry): Flow<EntryNewChapters?> {
        if (!automaticDownload.isApplicable(entry.type)) return flowOf(null)
        val kinds = work.all.filter { it.isApplicable(entry.type) }
        val settings = merge(
            downloadPreferences.downloadNewEntryChapters.changes(),
            downloadPreferences.downloadNewEntryChapterCategories.changes(),
            downloadPreferences.downloadNewEntryChapterCategoriesExclude.changes(),
            *kinds.map { it.handler.preferences.newChapters.changes() }.toTypedArray(),
        )
            .map {}
            .onStart { emit(Unit) }
        val turnedOff = if (kinds.isEmpty()) {
            flowOf(emptyList())
        } else {
            combine(kinds.map { it.handler.turnedOff(entry) }) { it.toList() }
        }
        return combine(
            modes.subscribeByEntryId(entry.id),
            getCategories.subscribe(entry.id),
            settings,
            turnedOff,
        ) { own, categories, _, off ->
            val downloadMode = own.modeOf(EntryNewChapterAction.Download)
            val rule = policy.rule(entry, downloadMode, categories)
            EntryNewChapters(
                download = EntryNewChapterDownload(downloadMode, rule),
                work = kinds.mapIndexed { index, kind ->
                    val mode = own.modeOf(EntryNewChapterAction.Work(kind.kind))
                    EntryNewChapterWork(
                        kind = kind.kind,
                        mode = mode,
                        worksOn = !off[index] && rule.downloads && kind.worksOn(mode),
                        onByDefault = kind.handler.preferences.newChapters.get(),
                        turnedOff = off[index],
                    )
                },
            )
        }
            .distinctUntilChanged()
    }

    override suspend fun sharedChoices(entries: List<Entry>): List<EntryNewChapterSharedChoice> {
        val own = entries.associate { it.id to modes.getByEntryId(it.id) }
        val actions = listOf(EntryNewChapterAction.Download) +
            work.all.map { EntryNewChapterAction.Work(it.kind) }
        return actions.mapNotNull { action ->
            val applicable = entries.filter { isApplicable(action, it) }.ifEmpty { return@mapNotNull null }
            val shared = applicable.map { own.getValue(it.id).modeOf(action) }.distinct().singleOrNull()
            val turnedOff = action is EntryNewChapterAction.Work &&
                work.find(action.kind)?.let { kind -> applicable.all { kind.handler.turnedOff(it).first() } } == true
            EntryNewChapterSharedChoice(action, shared, turnedOff)
        }
    }

    override suspend fun setMode(
        entries: List<Entry>,
        action: EntryNewChapterAction,
        mode: EntryRuleMode,
    ): List<Entry> {
        val applicable = entries.filter { isApplicable(action, it) }
        modes.set(applicable.map(Entry::id), action.id, mode)
        if (action !is EntryNewChapterAction.Work || mode != EntryRuleMode.ALWAYS) return emptyList()
        val undownloaded = applicable.filter { entry ->
            val downloadMode = modes.getByEntryId(entry.id).modeOf(EntryNewChapterAction.Download)
            val rule = policy.rule(entry, downloadMode, getCategories.await(entry.id, entry.profileId))
            !rule.downloads && rule != EntryAutomaticDownloadRule.NotInLibrary
        }
        modes.set(undownloaded.map(Entry::id), EntryNewChapterAction.Download.id, EntryRuleMode.ALWAYS)
        return undownloaded
    }

    private fun isApplicable(action: EntryNewChapterAction, entry: Entry): Boolean = when (action) {
        EntryNewChapterAction.Download -> automaticDownload.isApplicable(entry.type)
        is EntryNewChapterAction.Work -> automaticDownload.isApplicable(entry.type) &&
            work.find(action.kind)?.isApplicable(entry.type) == true
    }

    private fun Map<String, EntryRuleMode>.modeOf(action: EntryNewChapterAction) =
        this[action.id] ?: EntryRuleMode.FOLLOW_RULES
}
