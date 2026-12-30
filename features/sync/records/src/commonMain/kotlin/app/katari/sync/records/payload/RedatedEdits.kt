package app.katari.sync.records.payload

import app.katari.sync.protocol.clock.HybridTimestamp
import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationStrategy
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.AbstractDecoder
import kotlinx.serialization.encoding.AbstractEncoder
import kotlinx.serialization.encoding.CompositeDecoder
import kotlinx.serialization.encoding.CompositeEncoder
import kotlinx.serialization.modules.EmptySerializersModule
import kotlinx.serialization.modules.SerializersModule

/** [payload] with every timestamp in it, however deeply nested ([newestEdit]), as [redate] gives it. */
fun <P> redatedEdits(
    serializer: KSerializer<P>,
    payload: P,
    redate: (HybridTimestamp) -> HybridTimestamp,
): P {
    val values = ArrayDeque<Any>()
    ValueWriter(values).encodeSerializableValue(serializer, payload)
    return ValueReader(values, redate).decodeSerializableValue(serializer)
}

/** Lists what a payload holds in the order its serializer names it, timestamps whole, for [ValueReader]. */
private class ValueWriter(private val values: ArrayDeque<Any>) : AbstractEncoder() {
    override val serializersModule: SerializersModule = EmptySerializersModule()

    override fun <T> encodeSerializableValue(serializer: SerializationStrategy<T>, value: T) {
        if (serializer.descriptor == TIMESTAMP) {
            values += value as HybridTimestamp
        } else {
            super.encodeSerializableValue(serializer, value)
        }
    }

    override fun beginCollection(descriptor: SerialDescriptor, collectionSize: Int): CompositeEncoder {
        values += collectionSize
        return this
    }

    override fun encodeValue(value: Any) {
        values += value
    }

    override fun encodeEnum(enumDescriptor: SerialDescriptor, index: Int) {
        values += index
    }

    override fun encodeNotNullMark() {
        values += true
    }

    override fun encodeNull() {
        values += false
    }
}

private class ValueReader(
    private val values: ArrayDeque<Any>,
    private val redate: (HybridTimestamp) -> HybridTimestamp,
) : AbstractDecoder() {
    override val serializersModule: SerializersModule = EmptySerializersModule()

    override fun <T> decodeSerializableValue(deserializer: DeserializationStrategy<T>): T {
        if (deserializer.descriptor != TIMESTAMP) return super.decodeSerializableValue(deserializer)
        @Suppress("UNCHECKED_CAST")
        return redate(decodeValue() as HybridTimestamp) as T
    }

    override fun decodeSequentially(): Boolean = true

    override fun decodeElementIndex(descriptor: SerialDescriptor): Int =
        error("${descriptor.serialName} isn't read in order")

    override fun decodeCollectionSize(descriptor: SerialDescriptor): Int = decodeValue() as Int

    override fun beginStructure(descriptor: SerialDescriptor): CompositeDecoder = this

    override fun decodeValue(): Any = values.removeFirst()

    override fun decodeEnum(enumDescriptor: SerialDescriptor): Int = decodeValue() as Int

    override fun decodeNotNullMark(): Boolean = decodeValue() as Boolean
}
