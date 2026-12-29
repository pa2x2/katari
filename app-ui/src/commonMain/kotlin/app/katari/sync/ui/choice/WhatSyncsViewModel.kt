package app.katari.sync.ui.choice

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.katari.core.metro.AppCoroutineScope
import app.katari.sync.client.firstsync.SettingsWinner
import app.katari.sync.client.part.ChoiceSet
import app.katari.sync.client.part.DataGroup
import app.katari.sync.client.part.DeviceChoices
import app.katari.sync.client.part.OtherDeviceChoices
import app.katari.sync.client.part.ProfileSync
import app.katari.sync.client.part.ProfileSyncStates
import app.katari.sync.client.part.SyncChoiceChanges
import app.katari.sync.client.preference.SyncPreferences
import app.katari.sync.client.setting.scope.MenuSettings
import app.katari.sync.client.setting.scope.SettingsArea
import app.katari.ui.di.AppUiScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import tachiyomi.core.common.util.lang.launchIO

/**
 * What syncs and its area pages: this device's choices as they change, and changing them. A choice made here goes
 * through [SyncChoiceChanges], which saves it and then brings what this device holds in line with it. That can take a
 * while, such as writing a profile's records here again, so it runs in the app's scope: leaving the screen meanwhile
 * would otherwise stop it after the choice was saved, and the device would keep holding back what it now syncs.
 */
@Inject
@ViewModelKey
@ContributesIntoMap(AppUiScope::class)
class WhatSyncsViewModel(
    private val changes: SyncChoiceChanges,
    profileStates: ProfileSyncStates,
    deviceChoices: DeviceChoices,
    val preferences: SyncPreferences,
    @AppCoroutineScope private val appScope: CoroutineScope,
) : ViewModel() {
    val choices: StateFlow<ChoiceSet> =
        preferences.choicesChanges().stateIn(viewModelScope, SharingStarted.Eagerly, preferences.choices())

    val profiles: StateFlow<List<ProfileSync>> =
        profileStates.profiles().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val otherDevices: StateFlow<List<OtherDeviceChoices>> =
        deviceChoices.others().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** Settings being turned back on that wait for the person to say whose values they keep. */
    internal val asking: StateFlow<SettingsAgain?>
        field = MutableStateFlow<SettingsAgain?>(null)

    fun syncData(group: DataGroup, on: Boolean) {
        appScope.launchIO { changes.syncData(group, on) }
    }

    fun syncArea(area: SettingsArea, on: Boolean) =
        syncAgain(SettingsAgain.Area(area), on) { changes.asksWhoseSettings(area) }

    /** Syncs the setting [key], the one titled [title], or keeps it on this device. */
    fun syncSetting(key: String, title: String, on: Boolean) =
        syncAgain(SettingsAgain.Setting(key, title), on) { changes.asksWhoseSetting(key) }

    fun syncMenu(menu: MenuSettings, on: Boolean) =
        syncAgain(SettingsAgain.Menu(menu), on) { changes.asksWhoseSettings(menu) }

    /** Turns [again] on, first asking whose values it keeps where [asks], or off. */
    private fun syncAgain(again: SettingsAgain, on: Boolean, asks: suspend () -> Boolean) {
        appScope.launchIO {
            if (on && asks()) asking.value = again else change(again, on, SettingsWinner.ACCOUNT)
        }
    }

    fun answer(keep: SettingsWinner) {
        val again = asking.value ?: return
        asking.value = null
        appScope.launchIO { change(again, on = true, keep = keep) }
    }

    fun dismissQuestion() {
        asking.value = null
    }

    private suspend fun change(again: SettingsAgain, on: Boolean, keep: SettingsWinner) = when (again) {
        is SettingsAgain.Area -> changes.syncArea(again.area, on, keep)
        is SettingsAgain.Setting -> changes.syncSetting(again.key, on, keep)
        is SettingsAgain.Menu -> changes.syncMenu(again.menu, on, keep)
    }

    fun syncProfile(profile: ProfileSync, on: Boolean) {
        appScope.launchIO { changes.syncProfile(profile.uuid, on) }
    }
}
