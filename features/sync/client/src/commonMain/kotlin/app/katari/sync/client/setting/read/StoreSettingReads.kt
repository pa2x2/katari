package app.katari.sync.client.setting.read

import app.katari.profiles.core.ProfileStore
import app.katari.profiles.sourcepreferences.SourceSettings
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import tachiyomi.core.common.preference.ProfilePreferenceOwnerRegistry

/** Reads the stores the app's preference classes and the sources read; which keys belong to a profile, from [owners]. */
@Inject
@ContributesBinding(AppScope::class)
class StoreSettingReads(
    private val profileStore: ProfileStore,
    private val sourceSettings: SourceSettings,
    private val owners: ProfilePreferenceOwnerRegistry,
) : SettingReads {
    override fun profileValue(profileId: Long, key: String): Any? = profileStore.profileStore(profileId).getAll()[key]

    override fun sharedValue(key: String): Any? = profileStore.basePreferenceStore().getAll()[key]

    override fun sourceValue(profileId: Long, sourceId: Long, key: String): Any? =
        sourceSettings.values(profileId, sourceId)[key]

    override fun profileKeys(profileId: Long): Set<String> = profileStore.profileStore(profileId).getAll().keys

    override fun sharedKeys(): Set<String> = profileStore.basePreferenceStore().getAll().keys

    override fun sourceKeys(profileId: Long): Map<Long, Set<String>> = sourceSettings.sourceIdsOf(profileId)
        .associateWith { sourceId -> sourceSettings.values(profileId, sourceId).keys }
        .filterValues { it.isNotEmpty() }

    override fun isProfileKey(key: String): Boolean = key in owners.ownership(existingKeys = setOf(key)).profileKeys
}
