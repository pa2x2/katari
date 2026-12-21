package app.katari.baselineprofile.library

import java.io.ByteArrayOutputStream

/**
 * Writes one protobuf message the way kotlinx-serialization's ProtoBuf encodes the app's backup models: integers and
 * booleans as varints, doubles as fixed64, strings and nested messages length-delimited, lists as repeated fields.
 */
internal class ProtoMessage {
    private val out = ByteArrayOutputStream()

    fun varint(field: Int, value: Long) {
        tag(field, WIRE_VARINT)
        writeVarint(value)
    }

    fun bool(field: Int, value: Boolean) = varint(field, if (value) 1L else 0L)

    fun double(field: Int, value: Double) {
        tag(field, WIRE_FIXED64)
        val bits = value.toRawBits()
        repeat(8) { byte -> out.write((bits ushr (8 * byte)).toInt() and 0xFF) }
    }

    fun string(field: Int, value: String) = bytes(field, value.encodeToByteArray())

    fun message(field: Int, build: ProtoMessage.() -> Unit) = bytes(field, ProtoMessage().apply(build).toByteArray())

    fun toByteArray(): ByteArray = out.toByteArray()

    private fun bytes(field: Int, value: ByteArray) {
        tag(field, WIRE_LENGTH_DELIMITED)
        writeVarint(value.size.toLong())
        out.write(value)
    }

    private fun tag(field: Int, wireType: Int) = writeVarint((field.toLong() shl 3) or wireType.toLong())

    private fun writeVarint(value: Long) {
        var rest = value
        while (rest and 0x7FL.inv() != 0L) {
            out.write(((rest and 0x7F) or 0x80).toInt())
            rest = rest ushr 7
        }
        out.write(rest.toInt())
    }

    private companion object {
        const val WIRE_VARINT = 0
        const val WIRE_FIXED64 = 1
        const val WIRE_LENGTH_DELIMITED = 2
    }
}
