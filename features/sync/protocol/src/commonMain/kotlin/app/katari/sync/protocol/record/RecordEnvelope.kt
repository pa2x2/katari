package app.katari.sync.protocol.record

import app.katari.sync.protocol.device.DeviceId
import app.katari.sync.protocol.file.FileReference
import kotlinx.serialization.Serializable
import kotlinx.serialization.protobuf.ProtoIntegerType
import kotlinx.serialization.protobuf.ProtoNumber
import kotlinx.serialization.protobuf.ProtoType

/**
 * One synced record as it travels and as the server stores it. Everything the server acts on is outside [payload]:
 * it keeps the newest envelope per [key] and accepts a push only when [basedOn] is the sequence it holds for that key,
 * which needs no look inside. Payloads could therefore be encrypted end to end without changing the protocol.
 */
@Serializable
data class RecordEnvelope(
    /** Opaque and unique within the account; the same record has the same key on every device. */
    @ProtoNumber(1) val key: String,
    /** What [payload] holds, such as an entry or a category. */
    @ProtoNumber(2) val kind: String,
    /** The format of [kind] the payload is written in; a device that cannot read it keeps the record until it can. */
    @ProtoNumber(3) val kindVersion: Int,
    /** The sequence of the server copy this change was made on, or 0 for a record the server has never had. */
    @ProtoNumber(4) val basedOn: Long = 0,
    /**
     * Picked by the device for this change and kept when the push is retried, so a retry after a lost answer is
     * recognised as the change the server already took rather than refused as stale.
     */
    @ProtoNumber(5) val changeId: String,
    @ProtoNumber(6) @ProtoType(ProtoIntegerType.FIXED) val device: DeviceId,
    /** A deletion, kept as a marker until every device has synced past it. */
    @ProtoNumber(7) val deleted: Boolean = false,
    /** Never read by the server. A deletion's payload may still carry the timestamps it is merged by. */
    @ProtoNumber(8) val payload: ByteArray = ByteArray(0),
    /**
     * Every file [payload] refers to. The server cannot read payloads, so this list is how it knows which files are
     * still in use: it keeps a file while the newest copy of some live record lists it. A deletion lists none.
     */
    @ProtoNumber(9) val files: List<FileReference> = emptyList(),
    /**
     * Records a device fetches together ahead of its position ([app.katari.sync.protocol.pull.GroupRequest]), such as
     * everything of one entry, named as opaquely as [key]; empty for none. A device sets it from the payload, the
     * server only stores it and finds records by it.
     */
    @ProtoNumber(10) val group: String = "",
) {
    /**
     * The most bytes this envelope takes encoded as one of a push's records, so a device keeps a push under a server's
     * request limit without encoding it twice. It counts every field, though one left at its default is not sent, and
     * three bytes for each character outside ASCII. Each field number is under 16, so each tag takes one byte.
     */
    fun encodedSizeAtMost(): Long = delimited(
        delimited(utf8AtMost(key)) + delimited(utf8AtMost(kind)) + varint(kindVersion.toLong()) + varint(basedOn) +
            delimited(utf8AtMost(changeId)) + FIXED64 + BOOLEAN + delimited(payload.size.toLong()) +
            files.sumOf { delimited(ENUM_AT_MOST + delimited(utf8AtMost(it.sha256)) + varint(it.size)) } +
            delimited(utf8AtMost(group)),
    )

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        return other is RecordEnvelope &&
            key == other.key &&
            kind == other.kind &&
            kindVersion == other.kindVersion &&
            basedOn == other.basedOn &&
            changeId == other.changeId &&
            device == other.device &&
            deleted == other.deleted &&
            payload.contentEquals(other.payload) &&
            files == other.files &&
            group == other.group
    }

    override fun hashCode(): Int {
        var result = key.hashCode()
        result = 31 * result + kind.hashCode()
        result = 31 * result + kindVersion
        result = 31 * result + basedOn.hashCode()
        result = 31 * result + changeId.hashCode()
        result = 31 * result + device.hashCode()
        result = 31 * result + deleted.hashCode()
        result = 31 * result + payload.contentHashCode()
        result = 31 * result + files.hashCode()
        result = 31 * result + group.hashCode()
        return result
    }
}

// Each with its one-byte tag
private const val FIXED64 = 9L
private const val BOOLEAN = 2L
private const val ENUM_AT_MOST = 11L

/** A field of [length] bytes, with its tag and length. */
private fun delimited(length: Long): Long = 1 + varintSize(length) + length

/** A varint field holding [value], with its tag. */
private fun varint(value: Long): Long = 1 + varintSize(value)

// Seven bits a byte; a negative value takes all ten
private fun varintSize(value: Long): Long =
    if (value < 0) 10 else maxOf(1, (Long.SIZE_BITS - value.countLeadingZeroBits() + 6) / 7).toLong()

// A UTF-16 unit takes at most three bytes in UTF-8, and a surrogate pair four, under the six counted for its two units
private fun utf8AtMost(text: String): Long = text.sumOf { if (it.code < 0x80) 1L else 3L }
