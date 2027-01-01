package app.katari.sync.client.extension

import app.katari.sync.client.account.DeviceDirectory
import app.katari.sync.client.apply.SyncWriting
import app.katari.sync.client.connection.SyncConnection
import app.katari.sync.client.kind.extension.DeviceInstall
import app.katari.sync.client.kind.extension.ExtensionRemoval
import app.katari.sync.client.kind.extension.InstalledExtensionKind
import app.katari.sync.client.kind.extension.InstalledExtensionPayload
import app.katari.sync.client.kind.extension.RemovedStore
import app.katari.sync.client.part.DataGroup
import app.katari.sync.client.part.DeviceChoices
import app.katari.sync.client.preference.SyncPreferences
import app.katari.sync.client.run.SyncRequest
import app.katari.sync.client.run.SyncRuns
import app.katari.sync.protocol.device.DeviceId
import app.katari.sync.protocol.device.LinkedDevice
import app.katari.sync.records.RecordKeys
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import tachiyomi.data.DatabaseHandler
import kotlin.time.Clock

/**
 * What the account's other devices did with their extensions, and what the person asked of all devices at once.
 * Devices no longer in the account count for nothing, and there is nothing while this device doesn't sync installed
 * extensions.
 */
@Inject
class OtherDeviceExtensions(
    private val handler: DatabaseHandler,
    private val connection: SyncConnection,
    private val devices: DeviceDirectory,
    private val deviceChoices: DeviceChoices,
    private val preferences: SyncPreferences,
    private val writing: SyncWriting,
    private val runs: SyncRuns,
) {
    /**
     * The extensions whose newest install or uninstall, of all the account's devices, was made on another device: what
     * this device is offered to do too. A change this device made since, either way, outweighs it.
     */
    fun subscribe(): Flow<List<OtherDeviceInstall>> = known().map { known ->
        known ?: return@map emptyList()
        known.records.mapNotNull { payload ->
            val newest = payload.newestElsewhere(known.thisDevice, known.names.keys) ?: return@mapNotNull null
            OtherDeviceInstall(
                pkgName = payload.pkgName,
                installed = newest.installed,
                deviceName = known.names.getValue(newest.device),
                changedAt = newest.changedAt,
            )
        }
    }
        .distinctUntilChanged()

    /** The uninstalls the person asked of all their devices on another one, that may still be to do here. */
    fun askedRemovals(): Flow<List<AskedRemoval>> = known().map { known ->
        known?.records.orEmpty().askedOf(known?.thisDevice, known?.names?.keys.orEmpty())
    }
        .distinctUntilChanged()

    /** The names of the other devices that have any of [pkgNames] and would uninstall it when asked ([removeEverywhere]). */
    suspend fun devicesWith(pkgNames: Collection<String>): List<String> {
        val having = known().first()?.records.orEmpty()
            .filter { it.pkgName in pkgNames }
            .flatMap { it.devices }
            .filter { it.installed }
            .mapTo(HashSet()) { it.device }
        if (having.isEmpty()) return emptyList()
        return asked().filter { it.id in having }.map { it.description.name }
    }

    /** Whether removing a store here removes it on other devices, which can then uninstall its extensions too. */
    suspend fun removesStoresEverywhere(): Boolean =
        connection.state().syncs && preferences.choices().syncs(DataGroup.EXTENSION_REPOSITORIES) &&
            asked().isNotEmpty()

    /**
     * Asks the account's other devices to uninstall [pkgNames], and with [store], which is being removed, whatever
     * else they have from it. This device's own are left to the caller.
     */
    suspend fun removeEverywhere(pkgNames: List<String>, store: RemovedStore? = null) {
        val device = connection.state().takeIf { it.syncs }?.device ?: return
        val asked = asked().map { it.id }
        if (asked.isEmpty()) return
        val removal = ExtensionRemoval(device, Clock.System.now().toEpochMilliseconds(), asked, store)
        writing.write { session ->
            pkgNames.forEach { pkgName ->
                val key = RecordKeys.derive(InstalledExtensionKind.name, pkgName)
                session.change(InstalledExtensionKind, key, InstalledExtensionPayload(pkgName, removal = removal))
            }
        }
        runs.request(SyncRequest(onlyIfChanged = true))
    }

    /** The other devices that take part in syncing installed extensions, as far as they told. */
    private suspend fun asked(): List<LinkedDevice> {
        if (!preferences.choices().syncs(DataGroup.INSTALLED_EXTENSIONS)) return emptyList()
        return deviceChoices.others().first()
            .filter { !it.device.backupsOnly && it.choices?.syncs(DataGroup.INSTALLED_EXTENSIONS) != false }
            .map { it.device }
    }

    /** Null while this device doesn't sync installed extensions. */
    private fun known(): Flow<Known?> = combine(
        connection.states(),
        preferences.choicesChanges(),
        handler.subscribeToList { sync_recordsQueries.byKind(InstalledExtensionKind.name) },
        handler.subscribeToList { extension_installsQueries.all() },
    ) { state, choices, rows, installs ->
        val thisDevice = state.takeIf { it.syncs }?.device ?: return@combine null
        if (!choices.syncs(DataGroup.INSTALLED_EXTENSIONS)) return@combine null
        val records = rows
            .filter { !it.deleted && InstalledExtensionKind.reads(it.kind_version.toInt()) }
            .map { InstalledExtensionKind.decode(it.payload) }
            .associateBy { it.pkgName }
        // The records get this device's installs when it next syncs, which may be long after
        val own = installs.associate { row ->
            val record = records[row.pkg_name] ?: InstalledExtensionPayload(row.pkg_name)
            val others = record.devices.filter { it.device != thisDevice }
            row.pkg_name to record.copy(devices = others + DeviceInstall(thisDevice, row.installed, row.changed_at))
        }
        Known(thisDevice, devices.listed(), (records + own).values.toList())
    }

    private class Known(
        val thisDevice: DeviceId,
        /** The account's devices and their names. */
        val names: Map<DeviceId, String>,
        val records: List<InstalledExtensionPayload>,
    )
}

/** The newest install or uninstall of an extension, made on the device named [deviceName]. */
data class OtherDeviceInstall(
    val pkgName: String,
    val installed: Boolean,
    val deviceName: String,
    /** Epoch milliseconds; 0 when the device had the extension before it kept its installs. */
    val changedAt: Long,
)

/**
 * An uninstall asked of this device, by itself or with the removed [store]. [pkgNames] are the extensions it can be
 * about: the one it names, or with a store all this device had then, of which only the store's are to go.
 */
data class AskedRemoval(
    val store: RemovedStore?,
    /** Epoch milliseconds. */
    val askedAt: Long,
    val pkgNames: Set<String>,
)

/**
 * What is asked of [thisDevice]. An extension counts only while this device's share says it was installed before the
 * asking: one installed since was wanted again, and one not kept yet may be such an install. One that any of
 * [accountDevices] installed since was wanted again too.
 */
internal fun List<InstalledExtensionPayload>.askedOf(
    thisDevice: DeviceId?,
    accountDevices: Set<DeviceId>,
): List<AskedRemoval> {
    if (thisDevice == null) return emptyList()
    fun InstalledExtensionPayload.stillAskedAt(askedAt: Long): Boolean =
        devices.any { it.device == thisDevice && it.installed && it.changedAt < askedAt } &&
            devices.none { it.device in accountDevices && it.installed && it.changedAt > askedAt }

    return mapNotNull { payload -> payload.removal?.takeIf { thisDevice in it.devices }?.let { payload to it } }
        // A store's removal is noted on each extension it took along
        .distinctBy { (payload, removal) -> Triple(removal.store ?: payload.pkgName, removal.askedOn, removal.askedAt) }
        .mapNotNull { (payload, removal) ->
            val candidates = if (removal.store == null) listOf(payload) else this
            val pkgNames = candidates.filter { it.stillAskedAt(removal.askedAt) }.mapTo(HashSet()) { it.pkgName }
            AskedRemoval(removal.store, removal.askedAt, pkgNames).takeIf { pkgNames.isNotEmpty() }
        }
}

/** The newest share of this device and of [accountDevices], when it isn't [thisDevice]'s. */
internal fun InstalledExtensionPayload.newestElsewhere(
    thisDevice: DeviceId,
    accountDevices: Set<DeviceId>,
): DeviceInstall? =
    devices
        .filter { it.device == thisDevice || it.device in accountDevices }
        .maxWithOrNull(DeviceInstall.ORDER)
        ?.takeIf { it.device != thisDevice }
