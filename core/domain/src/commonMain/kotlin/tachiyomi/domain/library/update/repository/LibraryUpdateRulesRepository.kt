package tachiyomi.domain.library.update.repository

import kotlinx.coroutines.flow.Flow
import tachiyomi.domain.library.model.EntryRuleMode
import tachiyomi.domain.library.update.model.CategoryUpdateRules

/** Update rules of the active profile, unless a profile is passed. */
interface LibraryUpdateRulesRepository {
    fun subscribeEntryMode(entryId: Long): Flow<EntryRuleMode>

    /** Entries whose mode is not [EntryRuleMode.FOLLOW_RULES]. */
    suspend fun getEntryModes(): Map<Long, EntryRuleMode>

    suspend fun getEntryModes(profileId: Long): Map<Long, EntryRuleMode>

    /** [getEntryModes], emitted again whenever an entry's mode changes. */
    fun subscribeEntryModes(): Flow<Map<Long, EntryRuleMode>>

    suspend fun setEntryMode(entryIds: Collection<Long>, mode: EntryRuleMode)

    /** Categories whose rules differ from the default; missing categories are checked and use the library rules. */
    suspend fun getCategoryRules(): Map<Long, CategoryUpdateRules>

    suspend fun getCategoryRules(profileId: Long): Map<Long, CategoryUpdateRules>

    fun subscribeCategoryRules(): Flow<Map<Long, CategoryUpdateRules>>

    suspend fun setCategoryRules(rules: CategoryUpdateRules)

    suspend fun setCategoryRules(profileId: Long, rules: CategoryUpdateRules)
}
