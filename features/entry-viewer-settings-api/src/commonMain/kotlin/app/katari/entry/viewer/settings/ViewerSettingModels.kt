package app.katari.entry.viewer.settings

import app.katari.entry.viewer.settings.shared.ReaderSharedSettingId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import tachiyomi.core.common.preference.Preference

enum class ViewerSettingScope {
    PROFILE_ONLY,
    PROFILE_WITH_ENTRY_OVERRIDE,
}

enum class ViewerSettingSource {
    PROCESSOR_DEFAULT,
    PROFILE,

    /** What the series' source suggests, which the series takes while it has no value of its own. */
    SUGGESTION,
    ENTRY,
}

enum class ViewerSettingsCategory {
    READER,
    PLAYER,
}

data class ViewerSettingId(
    val providerId: String,
    val key: String,
) {
    init {
        require(providerId.isNotBlank()) { "Viewer settings provider ID must not be blank" }
        require(providerId.length <= MAX_ID_LENGTH) { "Viewer settings provider ID is too long" }
        require(key.isNotBlank()) { "Viewer setting key must not be blank" }
        require(key.length <= MAX_ID_LENGTH) { "Viewer setting key is too long" }
    }

    private companion object {
        const val MAX_ID_LENGTH = 200
    }
}

data class ResolvedViewerSetting<T>(
    val effectiveValue: T,
    val source: ViewerSettingSource,
    val processorDefault: T,
    val profileValue: T?,
    val entryOverride: T?,
    val invalidProfileValue: Boolean = false,
    val invalidEntryOverride: Boolean = false,
    /** What the series' source suggests, null when it suggests nothing or the setting follows no suggestion. */
    val suggestedValue: T? = null,
) {
    /** The profile's value, or the processor's default where the profile sets none. */
    val profileDefault: T get() = profileValue ?: processorDefault

    /** The value without the entry's own, which dropping it returns to: the suggestion, else [profileDefault]. */
    val entryDefault: T get() = suggestedValue ?: profileDefault
}

interface ViewerSettingCodec<T> {
    fun encode(value: T): String
    fun decode(value: String): T?
}

class ViewerSettingDefinition<T>(
    val id: ViewerSettingId,
    val scope: ViewerSettingScope,
    val processorDefault: T,
    val profilePreference: Preference<T>,
    val codec: ViewerSettingCodec<T>,
    val validate: (T) -> Boolean = { true },
    /**
     * The value a series takes from its source's suggestions while it has none of its own, given the profile's value
     * so a suggestion can follow the person's own choice; null for a setting that follows no suggestion, or where the
     * series' source suggests nothing for it.
     */
    val suggest: ((suggestions: SourceSuggestions, profileDefault: T) -> T?)? = null,
) {
    init {
        require(validate(processorDefault)) { "Invalid processor default for $id" }
        require(validate(profilePreference.defaultValue())) { "Invalid profile default for $id" }
    }
}

interface ViewerSettingBinding<T> {
    val definition: ViewerSettingDefinition<T>
    val entryId: Long?
    val state: StateFlow<ResolvedViewerSetting<T>>

    fun resolveProfile(): ResolvedViewerSetting<T>
    fun setProfileValue(value: T)
    fun resetProfileValue()
    suspend fun setEntryOverride(value: T)
    suspend fun clearEntryOverride()
}

/**
 * A series' own values are kept for the title it shows as, so a merge's members share the merge's main title's values
 * whichever of them a viewer or background work asks with.
 */
interface ViewerSettingBinder {
    /** [definition] with the profile's value only. */
    fun <T> bind(definition: ViewerSettingDefinition<T>): ViewerSettingBinding<T>

    /**
     * Loads the current overrides of the series [entryId] belongs to before creating its live bindings.
     *
     * Runtime consumers should initialize the entry before presenting its content so every binding's
     * first state comes from one consistent persisted snapshot.
     */
    suspend fun initializeEntry(entryId: Long): ViewerSettingEntryBinder

    suspend fun <T> resolve(definition: ViewerSettingDefinition<T>, entryId: Long? = null): ResolvedViewerSetting<T>
}

interface ViewerSettingEntryBinder {
    /** The title the series' values are kept for: the merge's main title for a merge member. */
    val entryId: Long

    fun <T> bind(definition: ViewerSettingDefinition<T>): ViewerSettingBinding<T>
}

interface ViewerSettingsProvider {
    val id: String
    val category: ViewerSettingsCategory
    val displayName: String
    val description: String?
        get() = null
    val origin: String?
        get() = null
    val settings: List<ViewerSettingDefinition<*>>
    val sharedSettingDefinitions: Map<ReaderSharedSettingId, ViewerSettingDefinition<Boolean>>
        get() = emptyMap()

    /** Whether the viewer turns the pages of the entry [entryId] from right to left. */
    suspend fun turnsRightToLeft(entryId: Long, binder: ViewerSettingBinder): Boolean = false
}

data class ViewerSettingOverride(
    val entryId: Long,
    val settingId: ViewerSettingId,
    val encodedValue: String,
    val updatedAt: Long,
)

interface ViewerSettingOverrideRepository {
    suspend fun get(entryId: Long, settingId: ViewerSettingId): ViewerSettingOverride?
    fun observe(entryId: Long, settingId: ViewerSettingId): Flow<ViewerSettingOverride?>
    suspend fun getByEntryId(entryId: Long): List<ViewerSettingOverride>

    /** The overrides of each of [entryIds] that has any, by entry id. */
    suspend fun getByEntryIds(entryIds: Collection<Long>): Map<Long, List<ViewerSettingOverride>>

    /** How many entries, in every profile, set [settingId] to [encodedValue]. */
    suspend fun countWithValue(settingId: ViewerSettingId, encodedValue: String): Long
    suspend fun upsert(override: ViewerSettingOverride)
    suspend fun delete(entryId: Long, settingId: ViewerSettingId)
    suspend fun deleteByProviderForProfile(providerId: String, profileId: Long)
}
