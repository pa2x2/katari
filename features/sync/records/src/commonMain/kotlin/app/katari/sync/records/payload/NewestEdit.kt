package app.katari.sync.records.payload

import app.katari.sync.protocol.clock.HybridTimestamp
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationStrategy
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.AbstractEncoder
import kotlinx.serialization.encoding.CompositeEncoder
import kotlinx.serialization.modules.EmptySerializersModule
import kotlinx.serialization.modules.SerializersModule

/**
 * The newest timestamp anywhere in [payload], or null when it holds none: when the record was last edited. It is what
 * a deletion is compared with and which copy's untimed fields (a source's metadata) are the newer.
 *
 * Every payload stores its timestamps as [HybridTimestamp]s, so walking the payload through its serializer finds them
 * all, however deeply they are nested, without each kind listing its fields again.
 */
fun <P> newestEdit(serializer: KSerializer<P>, payload: P): HybridTimestamp? {
    var newest: HybridTimestamp? = null
    TimestampReader { if (newest.let { found -> found == null || it > found }) newest = it }
        .encodeSerializableValue(serializer, payload)
    return newest
}

/** When each edit [payload] holds was made, which tells one edit from any other; those never seen edited are left out. */
fun <P> editsOf(serializer: KSerializer<P>, payload: P): Set<HybridTimestamp> = buildSet {
    TimestampReader { if (it != Stamped.UNKNOWN_EDIT) add(it) }.encodeSerializableValue(serializer, payload)
}

private class TimestampReader(private val onTimestamp: (HybridTimestamp) -> Unit) : AbstractEncoder() {

    override val serializersModule: SerializersModule = EmptySerializersModule()

    override fun <T> encodeSerializableValue(serializer: SerializationStrategy<T>, value: T) {
        if (serializer.descriptor == TIMESTAMP) {
            onTimestamp(value as HybridTimestamp)
        } else {
            super.encodeSerializableValue(serializer, value)
        }
    }

    override fun beginStructure(descriptor: SerialDescriptor): CompositeEncoder = this

    override fun encodeValue(value: Any) = Unit

    override fun encodeNull() = Unit

    private companion object {
        val TIMESTAMP = HybridTimestamp.serializer().descriptor
    }
}
