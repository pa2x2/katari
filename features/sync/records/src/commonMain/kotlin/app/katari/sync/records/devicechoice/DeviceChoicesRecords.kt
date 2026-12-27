package app.katari.sync.records.devicechoice

import app.katari.sync.protocol.device.DeviceId
import app.katari.sync.records.RecordFormat
import app.katari.sync.records.RecordKeys

/** What each device of the account chose to sync, one record per device, keyed by its id. */
object DeviceChoicesRecords {
    val FORMAT = RecordFormat("device.sync-choices", 1, DeviceChoicesPayload.serializer())

    fun key(device: DeviceId): String = RecordKeys.derive(FORMAT.name, device.value.toString())
}
