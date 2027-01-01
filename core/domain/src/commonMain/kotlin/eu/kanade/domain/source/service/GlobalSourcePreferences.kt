package eu.kanade.domain.source.service

import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore

class GlobalSourcePreferences(
    preferenceStore: PreferenceStore,
) {
    val extensionRepos = preferenceStore.getStringSet("extension_repos", emptySet())

    val extensionUpdatesCount = preferenceStore.getInt("ext_updates_count", 0)

    val trustedExtensions = preferenceStore.getStringSet(
        Preference.appStateKey("trusted_extensions"),
        emptySet(),
    )

    /**
     * The installed extensions an added store vouched for, each as the exact version or file it was, kept after that
     * store is deleted here or by sync. `TrustExtension` rewrites it as extensions load.
     */
    val storeTrustedExtensions = preferenceStore.getStringSet(
        Preference.appStateKey("store_trusted_extensions"),
        emptySet(),
    )

    /**
     * Package names of extensions libraries need that the Library already suggested installing here, or that were
     * uninstalled here, so the suggestion only comes back for others.
     */
    val suggestedMissingExtensions = preferenceStore.getStringSet(
        Preference.appStateKey("suggested_missing_extensions"),
        emptySet(),
    )

    /**
     * The installs and uninstalls on the account's other devices the Library already suggested doing here, each as
     * its package name, whether it was an install and when, so the card only comes back for newer ones.
     */
    val suggestedOtherDeviceChanges = preferenceStore.getStringSet(
        Preference.appStateKey("suggested_other_device_changes"),
        emptySet(),
    )

    /** Package names of extensions the account's other devices installed that are never to be suggested here. */
    val declinedOtherDeviceInstalls = preferenceStore.getStringSet(
        Preference.appStateKey("declined_other_device_installs"),
        emptySet(),
    )

    /**
     * Epoch milliseconds when Local source's list was last left, which tells the titles the sync server got since; 0 until
     * it was.
     */
    val localTitlesSeenAt = preferenceStore.getLong(Preference.appStateKey("local_titles_seen_at"), 0L)

    /** Package names of extensions the account's other devices uninstalled that are never to be suggested here. */
    val declinedOtherDeviceUninstalls = preferenceStore.getStringSet(
        Preference.appStateKey("declined_other_device_uninstalls"),
        emptySet(),
    )

    /**
     * The uninstalls asked of every device that were done or refused here, each as its package name and when it was
     * asked, so none is done or brought up twice.
     */
    val answeredExtensionRemovals = preferenceStore.getStringSet(
        Preference.appStateKey("answered_extension_removals"),
        emptySet(),
    )
}
