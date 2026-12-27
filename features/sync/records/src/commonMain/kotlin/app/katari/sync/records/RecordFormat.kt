package app.katari.sync.records

import app.katari.sync.records.payload.UnknownFields
import kotlinx.serialization.KSerializer
import kotlinx.serialization.protobuf.ProtoBuf

/**
 * How records of one kind are written: the kind's name and format version as the envelope carries them, and the
 * payload.
 *
 * [name] and the payload's field numbers are a compatibility boundary. A field is added under an unused number; a
 * field that changes meaning, or is removed, makes a new [version], which whoever knows only older ones holds without
 * reading. A version whose payload still decodes the older ones' records reads them from [oldestReadableVersion] on.
 */
open class RecordFormat<P : Any>(
    val name: String,
    val version: Int,
    val serializer: KSerializer<P>,
    val oldestReadableVersion: Int = version,
    /**
     * The group a record travels in ([app.katari.sync.protocol.record.RecordEnvelope.group]), for a kind the server
     * writes as well.
     */
    val groupOf: (P) -> String? = { null },
) {
    private val fieldNumbers: Set<Int> by lazy { UnknownFields.numbersOf(serializer.descriptor) }

    fun reads(version: Int): Boolean = version in oldestReadableVersion..this.version

    fun decode(payload: ByteArray): P = ProtoBuf.decodeFromByteArray(serializer, payload)

    /** [payload], followed by the fields of [previous] that this version doesn't know (see [UnknownFields]). */
    fun encode(payload: P, previous: ByteArray?): ByteArray {
        val known = ProtoBuf.encodeToByteArray(serializer, payload)
        return if (previous == null) known else known + UnknownFields.of(previous, fieldNumbers)
    }
}
