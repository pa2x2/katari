package app.katari.sync.client.kind.setting

import app.katari.sync.client.apply.ApplyOutcome
import app.katari.sync.client.apply.LocalWrites
import app.katari.sync.client.capture.CaptureTrigger
import app.katari.sync.client.merge.latest
import app.katari.sync.client.part.ChoiceSet
import app.katari.sync.client.record.LocalRead
import app.katari.sync.client.record.LocalReads
import app.katari.sync.client.record.LocalRef
import app.katari.sync.client.record.SyncedKind
import app.katari.sync.client.setting.apply.LocalSetting
import app.katari.sync.client.setting.apply.localSetting
import app.katari.sync.client.setting.read.LocalPreference
import app.katari.sync.client.setting.scope.PreferenceScope
import app.katari.sync.client.setting.scope.PreferenceScopes
import app.katari.sync.client.setting.value.encodeSetting
import app.katari.sync.protocol.clock.HybridTimestamp
import app.katari.sync.records.RecordKeys
import app.katari.sync.records.payload.Stamped

/**
 * Preferences of one [scope] of the store all profiles share, one record per key for the whole account. Local ref:
 * `[key]`. A key that belongs to a profile is never one: restoring a backup writes the default profile's preferences
 * into the shared store as well, and those are the profile's, synced as [ProfileSettings].
 */
sealed class SharedSettings(name: String, private val scope: PreferenceScope) :
    SyncedKind<SharedSettingPayload>(name, 1, SharedSettingPayload.serializer(), Absence.KEEP) {
    override fun syncsOn(choices: ChoiceSet, payload: SharedSettingPayload) = choices.syncsSetting(payload.key)

    override fun settingKey(payload: SharedSettingPayload) = payload.key

    override val capture: List<CaptureTrigger> = emptyList()

    fun ref(key: String): LocalRef = LocalRef.of(key)

    override fun localPreference(ref: LocalRef) = LocalPreference(profileId = null, key = ref.text(0))

    override suspend fun read(reads: LocalReads, ref: LocalRef): LocalRead<SharedSettingPayload> {
        val key = ref.text(0)
        if (PreferenceScopes.of(key) != scope || reads.settings.isProfileKey(key)) {
            return LocalRead.NotSynced
        }
        val setting = reads.encodeSetting(key, reads.settings.sharedValue(key), profileId = null)
        return LocalRead.Found(
            key = RecordKeys.derive(name, setting.key, *setting.keySourceParts),
            parents = setting.parents,
        ) { previous, stamps ->
            SharedSettingPayload(
                key = setting.key,
                keySources = setting.keySources,
                value = stamps.field(3, setting.value, previous?.value),
            )
        }
    }

    override fun kept(payload: SharedSettingPayload, at: HybridTimestamp) =
        payload.copy(value = Stamped(payload.value.value, at))

    override fun merge(local: SharedSettingPayload, incoming: SharedSettingPayload) =
        local.copy(value = latest(local.value, incoming.value))

    override suspend fun apply(writes: LocalWrites, key: String, payload: SharedSettingPayload): ApplyOutcome {
        val setting = writes.localSetting(payload.key, payload.keySources, payload.value.value, profileUuid = null)
        if (setting !is LocalSetting.Ready) return (setting as LocalSetting.NotReady).outcome
        writes.settingArriving(null, setting.key, setting.value, payload.value.at)
        writes.settings.writeSharedValue(setting.key, setting.value)
        return ApplyOutcome.Applied(ref(setting.key))
    }

    companion object {
        /** The kind a shared preference [key] syncs as, or null for one that never syncs. */
        fun of(key: String): SharedSettings? = when (PreferenceScopes.of(key)) {
            PreferenceScope.PERSON -> SharedSettingKind
            PreferenceScope.DEVICE_BY_DEFAULT -> ChosenSharedSettingKind
            PreferenceScope.DEVICE -> null
        }
    }
}

/** Person-level preferences all profiles share. */
object SharedSettingKind : SharedSettings("setting.shared", PreferenceScope.PERSON)

/**
 * Shared preferences that stay on each device by default, from the devices that chose to sync them; a kind of its own
 * for the reason [ChosenProfileSettingKind] is.
 */
object ChosenSharedSettingKind : SharedSettings("setting.shared.chosen", PreferenceScope.DEVICE_BY_DEFAULT)
