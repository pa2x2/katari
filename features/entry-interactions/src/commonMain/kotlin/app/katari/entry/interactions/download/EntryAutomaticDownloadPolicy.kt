package app.katari.entry.interactions.download

import app.katari.entry.interactions.newchapters.EntryAutomaticDownloadRule
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.download.service.DownloadPreferences
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.entry.repository.EntryChapterRepository
import tachiyomi.domain.entry.service.numberKey
import tachiyomi.domain.library.model.EntryRuleMode

internal class EntryAutomaticDownloadPolicy(
    private val entryChapterRepository: EntryChapterRepository,
    private val downloadPreferences: DownloadPreferences,
) {
    suspend fun evaluate(
        entry: Entry,
        mode: EntryRuleMode,
        categories: List<Category>,
        newChapters: List<EntryChapter>,
    ): EntryAutomaticDownloadPolicyDecision {
        val rule = rule(entry, mode, categories)
        val unreadOnly = downloadPreferences.downloadNewUnreadEntryChaptersOnly.get()
        val candidates = when {
            !rule.downloads -> emptyList()
            !unreadOnly -> newChapters
            else -> newChapters.withoutPreviouslyConsumedNumbers(entry.id)
        }
        return EntryAutomaticDownloadPolicyDecision(candidates, newChapters.isNotEmpty(), rule, unreadOnly)
    }

    /** The rule that decides whether [entry], with its own [mode] and in [categories], has new chapters downloaded. */
    fun rule(entry: Entry, mode: EntryRuleMode, categories: List<Category>): EntryAutomaticDownloadRule {
        if (!entry.favorite) return EntryAutomaticDownloadRule.NotInLibrary
        when (mode) {
            EntryRuleMode.ALWAYS -> return EntryAutomaticDownloadRule.EntryAlways
            EntryRuleMode.NEVER -> return EntryAutomaticDownloadRule.EntryNever
            EntryRuleMode.FOLLOW_RULES -> Unit
        }
        if (!downloadPreferences.downloadNewEntryChapters.get()) return EntryAutomaticDownloadRule.SwitchedOff
        val categoryIds = categories.map(Category::id).ifEmpty { listOf(Category.UNCATEGORIZED_ID) }
        val included = downloadPreferences.downloadNewEntryChapterCategories.get().map(String::toLong)
        val excluded = downloadPreferences.downloadNewEntryChapterCategoriesExclude.get().map(String::toLong)
        categoryIds.firstOrNull { it in excluded }?.let { return EntryAutomaticDownloadRule.CategoryExcluded(it) }
        if (included.isEmpty()) return EntryAutomaticDownloadRule.AllCategories
        return categoryIds.firstOrNull { it in included }?.let(EntryAutomaticDownloadRule::CategoryIncluded)
            ?: EntryAutomaticDownloadRule.NotIncluded
    }

    private suspend fun List<EntryChapter>.withoutPreviouslyConsumedNumbers(entryId: Long): List<EntryChapter> {
        val consumedChapterNumbers = entryChapterRepository.getChaptersByEntryIdAwait(entryId)
            .asSequence()
            .filter { it.read && it.isRecognizedNumber }
            .map { it.numberKey }
            .toSet()
        return filterNot { it.numberKey in consumedChapterNumbers }
    }
}

internal data class EntryAutomaticDownloadPolicyDecision(
    val candidates: List<EntryChapter>,
    val hasNewChapters: Boolean,
    val rule: EntryAutomaticDownloadRule,
    val unreadOnly: Boolean,
) {
    val blocker: EntryAutomaticDownloadBlocker? = when {
        !hasNewChapters -> EntryAutomaticDownloadBlocker.EMPTY_SELECTION
        rule == EntryAutomaticDownloadRule.NotInLibrary -> EntryAutomaticDownloadBlocker.ENTRY_NOT_IN_LIBRARY
        rule == EntryAutomaticDownloadRule.EntryNever -> EntryAutomaticDownloadBlocker.ENTRY_NEVER
        rule == EntryAutomaticDownloadRule.SwitchedOff -> EntryAutomaticDownloadBlocker.DISABLED
        !rule.downloads -> EntryAutomaticDownloadBlocker.CATEGORY_POLICY_REJECTED
        unreadOnly && candidates.isEmpty() -> EntryAutomaticDownloadBlocker.NO_UNREAD_CANDIDATES
        else -> null
    }

    init {
        check((blocker == null) == candidates.isNotEmpty()) {
            "Automatic-download policy must select candidates exactly when its context is applicable"
        }
    }
}
