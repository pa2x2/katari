package app.katari.sync.client.part

import app.cash.sqldelight.async.coroutines.awaitAsList
import app.katari.sync.client.apply.ApplySession
import app.katari.sync.client.apply.SyncWriting
import app.katari.sync.client.connection.SyncConnection
import app.katari.sync.client.file.capture.FileCapture
import app.katari.sync.client.file.local.HeldFiles
import app.katari.sync.client.file.local.dataGroup
import app.katari.sync.client.firstsync.ExistingRows
import app.katari.sync.client.firstsync.SettingsWinner
import app.katari.sync.client.kind.profile.ProfileKind
import app.katari.sync.client.outbox.recordEditsMadeNow
import app.katari.sync.client.outbox.recordUnstamped
import app.katari.sync.client.preference.SyncPreferences
import app.katari.sync.client.record.LocalRef
import app.katari.sync.client.run.SyncRuns
import app.katari.sync.client.setting.read.SettingReads
import app.katari.sync.client.setting.read.settingRecords
import app.katari.sync.client.setting.scope.MenuSettings
import app.katari.sync.client.setting.scope.PreferenceScope
import app.katari.sync.client.setting.scope.PreferenceScopes
import app.katari.sync.client.setting.scope.SettingsArea
import app.katari.sync.protocol.file.FileCategory
import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.data.backup.destination.BackupBeforeChange
import kotlinx.coroutines.withTimeoutOrNull
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.minusAssign
import tachiyomi.core.common.preference.plusAssign
import tachiyomi.data.DatabaseHandler
import kotlin.time.Duration.Companion.seconds

/**
 * Changes what this device syncs. A choice is saved first, so every drain and apply after it follows it; then the
 * records here are brought in line with it ([ChoiceFollowing]) and a sync run pushes what was let go. A
 * device that isn't linked only saves the choice, which its first sync follows.
 */
@Inject
class SyncChoiceChanges(
    private val handler: DatabaseHandler,
    private val preferences: SyncPreferences,
    private val writing: SyncWriting,
    private val settings: SettingReads,
    private val connection: SyncConnection,
    private val runs: SyncRuns,
    private val fileCapture: FileCapture,
    private val heldFiles: HeldFiles,
    private val existingRows: ExistingRows,
    private val profileArrivals: ProfileArrivals,
    private val following: ChoiceFollowing,
    private val backupBeforeChange: BackupBeforeChange,
) {
    /**
     * Turns syncing [group] on or off. Turned on, a file changed here meanwhile goes to the account when it is
     * newer than the one there ([FileCapture.rescan]), and what the device recorded of local titles before it could sync
     * them joins, filling in what the account lacks ([ExistingRows]).
     */
    suspend fun syncData(group: DataGroup, on: Boolean) {
        val files = FileCategory.entries.firstOrNull { it.dataGroup == group }
        val bringsLocalTitles = on && group == DataGroup.LOCAL_SOURCE
        if (bringsLocalTitles && connection.state().syncs) existingRows.queueUnrecorded()
        change(
            after = { if (bringsLocalTitles) handler.await { sync_local_sourceQueries.touchAll() } },
            then = { if (on && files != null) fileCapture.rescan(files) },
        ) {
            if (group.offAtFirst) {
                preferences.dataOn.include(group.name, on)
            } else {
                preferences.dataOff.include(group.name, !on)
            }
        }
    }

    /**
     * Turns syncing the profile [uuid] on or off, which also answers whether a profile made on another device comes
     * here. Switched off, a profile that is here stays as it is and each side keeps its changes; switched on, the two
     * merge. Every device syncs its default profile.
     */
    suspend fun syncProfile(uuid: String, on: Boolean) {
        if (!on) return stopSyncingProfile(uuid)
        if (connection.state().syncs) {
            profileArrivals.bring(uuid) { saveProfile(uuid, on = true) }
            runs.request()
        } else {
            saveProfile(uuid, on = true)
        }
    }

    /**
     * Takes the profile [uuid], which must not be the open one, off this device, where it no longer syncs. It stays in
     * the account, and [syncProfile] brings it back, with what couldn't be sent before ([changesNotSent]).
     */
    suspend fun removeProfileHere(uuid: String) {
        if (connection.state().syncs) {
            val _ = withTimeoutOrNull(SENDING_TAKES_AT_MOST) { sendChanges(uuid) }
            fileCapture.flush()
            heldFiles.keep(writing.write { it.unsentOf(uuid) }.files)
        }
        val _ = backupBeforeChange.make(uuid)
        stopSyncingProfile(uuid) { it.removeProfile(uuid) }
    }

    /** How many changes made in the profile [uuid] here the server doesn't have, once those that can be are sent. */
    suspend fun changesNotSent(uuid: String): Int {
        sendChanges(uuid)
        return writing.write { it.unsentOf(uuid) }.changes
    }

    private suspend fun sendChanges(uuid: String) {
        if (!preferences.choices().syncsProfile(uuid)) return
        val _ = runs.runAndWait()
    }

    private suspend fun stopSyncingProfile(uuid: String, before: suspend (ApplySession) -> Unit = {}) =
        change(before = before) { saveProfile(uuid, on = false) }

    private fun saveProfile(uuid: String, on: Boolean) {
        require(uuid != ProfileKind.DEFAULT_UUID) { "Every device syncs its default profile" }
        preferences.profilesOff.include(uuid, !on)
        preferences.profilesAsking -= uuid
        if (!on) preferences.profilesArriving -= uuid
    }

    /**
     * Whether turning [area] back on asks whose settings to keep: this device changed them while it didn't sync them.
     * Settings the device left alone meanwhile take the account's either way.
     */
    suspend fun asksWhoseSettings(area: SettingsArea): Boolean =
        asksWhoseSettings { it.copy(areasOff = it.areasOff - area) }

    /** [asksWhoseSettings] for [menu]'s settings turned back on. */
    suspend fun asksWhoseSettings(menu: MenuSettings): Boolean =
        asksWhoseSettings { it.copy(menusOff = it.menusOff - menu) }

    /** [asksWhoseSettings] for the setting [key] turned back on, or chosen to sync. */
    suspend fun asksWhoseSetting(key: String): Boolean = asksWhoseSettings { it.withSettingSynced(key) }

    private suspend fun asksWhoseSettings(turnOn: (ChoiceSet) -> ChoiceSet): Boolean =
        connection.state().syncs && writing.write { it.changedWhileOff(turnOn) }

    /**
     * Turns syncing [area] on or off. Turned on, the settings the device changed meanwhile give way to the account's,
     * or, when [keep] is [SettingsWinner.DEVICE], are recorded as changed now, so they win over the account's here
     * and on every other device.
     */
    suspend fun syncArea(area: SettingsArea, on: Boolean, keep: SettingsWinner = SettingsWinner.ACCOUNT) {
        if (on && keep == SettingsWinner.DEVICE) {
            handler.recordEditsMadeNow(
                settingRecords(withSources = area == SettingsArea.EXTENSION_SETTINGS) {
                    PreferenceScopes.markOf(it)?.area == area
                },
            )
        }
        change(before = { if (on && keep == SettingsWinner.ACCOUNT) it.keepAccountSettings(area) }) {
            preferences.areasOff.include(area.name, !on)
        }
    }

    /**
     * Keeps one setting of an area that syncs out of it, or brings it back; a setting that stays on each device by
     * default is instead chosen to sync. Brought in, it takes the account's value, and the value here fills in only
     * where the account has none; with [keep] as [SettingsWinner.DEVICE], the value here wins instead, as [syncArea]'s.
     */
    suspend fun syncSetting(key: String, on: Boolean, keep: SettingsWinner = SettingsWinner.ACCOUNT) {
        val scope = PreferenceScopes.markOf(key)?.scope
        require(scope == PreferenceScope.PERSON || scope == PreferenceScope.DEVICE_BY_DEFAULT) { "$key never syncs" }
        val keys = setOf(key)
        if (on) bringIn(keys, keep)
        change(before = { if (on && keep == SettingsWinner.ACCOUNT) it.keepAccountSettings(keys) }) {
            if (scope == PreferenceScope.PERSON) {
                preferences.settingsOff.include(key, !on)
            } else {
                preferences.settingsOn.include(key, on)
            }
        }
    }

    /** [syncSetting] for every setting of [menu], which sync or stay together. */
    suspend fun syncMenu(menu: MenuSettings, on: Boolean, keep: SettingsWinner = SettingsWinner.ACCOUNT) {
        val keys = PreferenceScopes.keysOf(menu)
        if (on) bringIn(keys, keep)
        change(before = { if (on && keep == SettingsWinner.ACCOUNT) it.keepAccountSettings(keys) }) {
            preferences.menusOff.include(menu.name, !on)
        }
    }

    /** Records the settings [keys] being brought in, to win over the account's or only to fill in what it lacks. */
    private suspend fun bringIn(keys: Set<String>, keep: SettingsWinner) {
        val records = settingRecords(withSources = false) { it in keys }
        when (keep) {
            SettingsWinner.DEVICE -> handler.recordEditsMadeNow(records)
            SettingsWinner.ACCOUNT -> handler.recordUnstamped(records)
        }
    }

    /** The settings of every profile this device syncs that [including] picks, as [settingRecords] are. */
    private suspend fun settingRecords(
        withSources: Boolean,
        including: (key: String) -> Boolean,
    ): List<Pair<String, LocalRef>> {
        val choices = preferences.choices()
        val profiles = handler.await { sync_local_rowsQueries.profiles().awaitAsList() }
        return profiles.filter { choices.syncsProfile(it.uuid) }.flatMap { profile ->
            settings.settingRecords(profile._id, profile.uuid == ProfileKind.DEFAULT_UUID, including, withSources)
        }
    }

    /**
     * Saves a choice with [save] and brings this device in line with it: [before] and [after] run in the same write as
     * [ApplySession.followChoices], and [then] once it is done, before the sync run it asks for.
     */
    private suspend fun change(
        before: suspend (ApplySession) -> Unit = {},
        after: suspend (ApplySession) -> Unit = {},
        then: suspend () -> Unit = {},
        save: () -> Unit,
    ) {
        if (!connection.state().syncs) return save()
        following.change(before, after, then, save)
        runs.request()
    }

    private companion object {
        val SENDING_TAKES_AT_MOST = 30.seconds
    }
}

private fun Preference<Set<String>>.include(value: String, included: Boolean) {
    if (included) this += value else this -= value
}
