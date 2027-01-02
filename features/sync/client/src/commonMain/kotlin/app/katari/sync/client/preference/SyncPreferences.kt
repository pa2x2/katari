package app.katari.sync.client.preference

import app.katari.profiles.core.ProfileStore
import app.katari.sync.client.part.ChoiceFollowing
import app.katari.sync.client.part.ChoiceSet
import app.katari.sync.client.part.DataGroup
import app.katari.sync.client.part.ProfileArrivals
import app.katari.sync.client.part.enumsNamed
import app.katari.sync.client.setting.scope.MenuSettings
import app.katari.sync.client.setting.scope.PreferenceScope
import app.katari.sync.client.setting.scope.SettingsArea
import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.source.entry.EntryType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import tachiyomi.core.common.preference.Preference

/** Sync's own options (D050), the device's alone like every setting about how this device syncs. */
@Inject
class SyncPreferences(profileStore: ProfileStore) {
    private val store = profileStore.basePreferenceStore()

    /** Whether a first download, and later covers and fonts, may use a metered network; records always may. */
    val useMobileData: Preference<Boolean> = store.getBoolean("sync_use_mobile_data", false)

    /** Whether the device syncs on a schedule while the app is closed. */
    val syncInBackground: Preference<Boolean> = store.getBoolean("sync_in_background", true)

    /**
     * Whether, while the device syncs in the background, it stays connected to the server so other devices' changes
     * and messages come at once, rather than syncing every [backgroundInterval]. Only where the platform has to keep
     * the app running for it ([app.katari.sync.client.trigger.SyncBackgroundAccess.keepConnected]).
     */
    val instant: Preference<Boolean> = store.getBoolean("sync_instant", false)

    /** Minutes between background syncs; one of [BACKGROUND_INTERVALS]. */
    val backgroundInterval: Preference<Int> = store.getInt("sync_background_interval", 30)

    /** Whether syncing is paused here: edits are still recorded, and go once it resumes. */
    val paused: Preference<Boolean> = store.getBoolean("sync_paused", false)

    /**
     * Whether changes, this device's and the account's, sync on mobile data; when not, they wait for Wi-Fi, and
     * opening a title still fetches its progress on any network.
     */
    val changesOnMobileData: Preference<Boolean> = store.getBoolean("sync_changes_on_mobile_data", true)

    // What this device syncs. App state: a backup restored on another device must not carry them there.
    val dataOff: Preference<Set<String>> = store.getStringSet(Preference.appStateKey("sync_data_off"))

    /** The groups that are off until turned on ([DataGroup.offAtFirst]) that this device syncs. */
    val dataOn: Preference<Set<String>> = store.getStringSet(Preference.appStateKey("sync_data_on"))

    /** The types of local titles whose files stay on this device unless the person says otherwise for one of them. */
    val localTypesKept: Preference<Set<String>> = store.getStringSet(Preference.appStateKey("sync_local_types_kept"))

    /** The types of local titles that go to the server unless the person says otherwise for one of them. */
    fun localTypesSent(): Set<EntryType> = EntryType.entries.filterTo(LinkedHashSet()) {
        it.name !in
            localTypesKept.get()
    }

    fun localTypesSentChanges(): Flow<Set<EntryType>> = localTypesKept.changes().map { localTypesSent() }

    /**
     * The uuid of the profile this device keeps all files of every local title for, each of which joins its library;
     * empty while it doesn't.
     */
    val localFilesKeptFor: Preference<String> = store.getString(Preference.appStateKey("sync_local_files_kept_for"), "")
    val areasOff: Preference<Set<String>> = store.getStringSet(Preference.appStateKey("sync_areas_off"))

    /** Settings kept out of an area this device syncs. */
    val settingsOff: Preference<Set<String>> = store.getStringSet(Preference.appStateKey("sync_settings_off"))

    /** Menus whose settings ([MenuSettings]) are kept out of an area this device syncs. */
    val menusOff: Preference<Set<String>> = store.getStringSet(Preference.appStateKey("sync_menus_off"))

    /** Settings that stay on each device by default that this device syncs ([PreferenceScope.DEVICE_BY_DEFAULT]). */
    val settingsOn: Preference<Set<String>> = store.getStringSet(Preference.appStateKey("sync_settings_on"))

    /** The uuids of profiles this device doesn't sync: those kept to itself, and the account's not on it. */
    val profilesOff: Preference<Set<String>> = store.getStringSet(Preference.appStateKey("sync_profiles_off"))

    /** The uuids of profiles made on another device that wait for the person to say whether they come here. */
    val profilesAsking: Preference<Set<String>> = store.getStringSet(Preference.appStateKey("sync_profiles_asking"))

    /** The uuids of profiles switched on whose records aren't all taken in yet ([ProfileArrivals]). */
    val profilesArriving: Preference<Set<String>> = store.getStringSet(Preference.appStateKey("sync_profiles_arriving"))

    /**
     * Whether the records here are in line with what this device chose to sync ([ChoiceFollowing]). Never set by a
     * version that didn't note it, so the first run of this one finishes what was cut off there.
     */
    val choicesFollowed: Preference<Boolean> =
        store.getBoolean(Preference.appStateKey("sync_choices_followed"), false)

    /** Whether a profile made on another device asks before it arrives here. */
    val askBeforeNewProfiles: Preference<Boolean> =
        store.getBoolean(Preference.appStateKey("sync_ask_before_new_profiles"), false)

    /**
     * Whether this device has kept the extensions it installs ([app.katari.sync.client.extension.InstalledExtensionLog])
     * before. App state, so a backup restored elsewhere doesn't make that device's first extensions look new.
     */
    val installedExtensionsKept: Preference<Boolean> =
        store.getBoolean(Preference.appStateKey("sync_installed_extensions_kept"), false)

    /** Whether the hint that a setting's mark is its sync choice was dismissed, or a mark's choice opened. */
    val markHintSeen: Preference<Boolean> = store.getBoolean(Preference.appStateKey("sync_mark_hint_seen"), false)

    companion object {
        /** The intervals background syncs run at, in minutes; Android runs periodic work at least 15 minutes apart. */
        val BACKGROUND_INTERVALS = listOf(15, 30, 60, 180, 360, 720, 1440)
    }

    /** [choices] as they change. */
    fun choicesChanges(): Flow<ChoiceSet> = combine(
        listOf(
            dataOff.changes(),
            dataOn.changes(),
            areasOff.changes(),
            settingsOff.changes(),
            menusOff.changes(),
            settingsOn.changes(),
            profilesOff.changes(),
            profilesAsking.changes(),
            askBeforeNewProfiles.changes(),
        ),
    ) { choices() }.distinctUntilChanged()

    fun choices(): ChoiceSet = ChoiceSet(
        dataOff = dataOff.get().enumsNamed(DataGroup.entries),
        dataOn = dataOn.get().enumsNamed(DataGroup.entries),
        areasOff = areasOff.get().enumsNamed(SettingsArea.entries),
        settingsOff = settingsOff.get(),
        menusOff = menusOff.get().enumsNamed(MenuSettings.entries),
        settingsOn = settingsOn.get(),
        profilesOff = profilesOff.get() + profilesAsking.get(),
        askBeforeNewProfiles = askBeforeNewProfiles.get(),
    )
}
