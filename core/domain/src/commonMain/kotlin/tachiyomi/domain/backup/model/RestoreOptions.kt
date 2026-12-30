package tachiyomi.domain.backup.model

import dev.icerock.moko.resources.StringResource
import tachiyomi.i18n.*

/**
 * What to restore. [profileUuids] picks which of a backup's profiles to restore; null restores all of them. A backup
 * without profiles restores into [newProfileId], or the active profile when it is null.
 */
data class RestoreOptions(
    val libraryEntries: Boolean = true,
    val categories: Boolean = true,
    val appSettings: Boolean = true,
    val extensionStores: Boolean = true,
    val sourceSettings: Boolean = true,
    val profileUuids: Set<String>? = null,
    /**
     * Whether every device of the sync account returns to the backup (D046a), rather than this one filling in what
     * is older or missing; only offered while the device syncs, with every part and profile restored.
     */
    val rollBackAccount: Boolean = false,
    /**
     * Whether titles, profiles and the like removed after the backup was made come back on every device of the sync
     * account; only offered while the device syncs, without [rollBackAccount], which brings them back anyway.
     */
    val bringBackRemoved: Boolean = false,
    /**
     * A profile made for restoring a backup without profiles into. The settings all profiles share stay as they are
     * on this device, so restoring into it changes no other profile.
     */
    val newProfileId: Long? = null,
) {

    fun asBooleanArray() = booleanArrayOf(
        libraryEntries,
        categories,
        appSettings,
        extensionStores,
        sourceSettings,
    )

    fun canRestore() = libraryEntries || categories || appSettings || extensionStores || sourceSettings

    companion object {
        val options = listOf(
            Entry(
                label = MR.strings.label_library,
                effect = MR.strings.restore_effect_library,
                getter = RestoreOptions::libraryEntries,
                setter = { options, enabled -> options.copy(libraryEntries = enabled) },
            ),
            Entry(
                label = MR.strings.categories,
                effect = MR.strings.restore_effect_categories,
                getter = RestoreOptions::categories,
                setter = { options, enabled -> options.copy(categories = enabled) },
            ),
            Entry(
                label = MR.strings.app_settings,
                effect = MR.strings.restore_effect_settings,
                replaces = true,
                getter = RestoreOptions::appSettings,
                setter = { options, enabled -> options.copy(appSettings = enabled) },
            ),
            Entry(
                label = MR.strings.extensionStores,
                effect = MR.strings.restore_effect_extension_stores,
                getter = RestoreOptions::extensionStores,
                setter = { options, enabled -> options.copy(extensionStores = enabled) },
            ),
            Entry(
                label = MR.strings.source_settings,
                effect = MR.strings.restore_effect_settings,
                replaces = true,
                getter = RestoreOptions::sourceSettings,
                setter = { options, enabled -> options.copy(sourceSettings = enabled) },
            ),
        )

        fun fromBooleanArray(
            array: BooleanArray,
            profileUuids: Set<String>?,
            rollBackAccount: Boolean,
            newProfileId: Long?,
        ) = RestoreOptions(
            libraryEntries = array[0],
            categories = array[1],
            appSettings = array[2],
            extensionStores = array[3],
            sourceSettings = array[4],
            profileUuids = profileUuids,
            rollBackAccount = rollBackAccount,
            newProfileId = newProfileId,
        )
    }

    data class Entry(
        val label: StringResource,
        /** What restoring it does to what is on this device. */
        val effect: StringResource,
        val getter: (RestoreOptions) -> Boolean,
        val setter: (RestoreOptions, Boolean) -> RestoreOptions,
        /** Whether it takes the place of what is on this device, rather than being added to it. */
        val replaces: Boolean = false,
    )
}
