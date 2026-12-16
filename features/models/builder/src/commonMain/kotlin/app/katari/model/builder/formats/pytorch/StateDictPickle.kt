package app.katari.model.builder.formats.pytorch

import app.katari.model.builder.UnsupportedModelException
import java.nio.ByteBuffer
import java.nio.ByteOrder

internal class StorageReference(val kind: String, val key: String)

internal class TensorReference(
    val storage: StorageReference,
    val offset: Int,
    val shape: List<Int>,
    val strides: List<Int>,
)

/**
 * Reads the pickle `torch.save` writes for a state dict without executing anything: it knows only the opcodes such a
 * pickle uses and the globals that rebuild dicts and tensors, and refuses every other call.
 */
internal fun readStateDictPickle(data: ByteArray): Map<String, TensorReference> {
    val machine = PickleMachine(ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN))
    val result = machine.run() as? PickleDict ?: throw UnsupportedModelException("checkpoint is not a state dict")
    val stateDict = wrapperKeys.firstNotNullOfOrNull { result.entries[it] as? PickleDict } ?: result
    return stateDict.entries.entries.associate { (name, value) ->
        if (name !is String || value !is TensorReference) throw UnsupportedModelException("state dict entry $name")
        name to value
    }
}

/** Training checkpoints, BasicSR's among them, keep the state dict under one of these keys, the first found wins. */
private val wrapperKeys = listOf("model_state_dict", "state_dict", "params_ema", "params-ema", "params", "model", "net")

private class Global(val module: String, val name: String)

private object Mark

private class PickleDict {
    val entries = LinkedHashMap<Any?, Any?>()
}

private val allowedGlobals = setOf(
    "collections" to "OrderedDict",
    "torch._utils" to "_rebuild_tensor_v2",
    "torch" to "FloatStorage",
    "torch" to "HalfStorage",
    "torch" to "BFloat16Storage",
    "torch" to "LongStorage",
    "torch" to "IntStorage",
)

private class PickleMachine(private val data: ByteBuffer) {
    private val stack = ArrayList<Any?>()
    private val memo = HashMap<Int, Any?>()

    fun run(): Any? {
        while (true) {
            when (val opcode = data.get().toInt() and 0xFF) {
                PROTO -> data.get()
                GLOBAL -> push(global(line(), line()))
                BINPUT -> memo[data.get().toInt() and 0xFF] = stack.last()
                LONG_BINPUT -> memo[data.getInt()] = stack.last()
                BINGET -> push(memo.getValue(data.get().toInt() and 0xFF))
                LONG_BINGET -> push(memo.getValue(data.getInt()))
                EMPTY_TUPLE -> push(emptyList<Any?>())
                EMPTY_DICT -> push(PickleDict())
                MARK -> push(Mark)
                TUPLE -> push(popToMark())
                TUPLE1 -> push(listOf(pop()))
                TUPLE2 -> push(pop(2))
                TUPLE3 -> push(pop(3))
                BINUNICODE -> push(ByteArray(data.getInt()).also(data::get).decodeToString())
                BININT1 -> push(data.get().toInt() and 0xFF)
                BININT2 -> push(data.getShort().toInt() and 0xFFFF)
                BININT -> push(data.getInt())
                NEWFALSE -> push(false)
                NEWTRUE -> push(true)
                NONE -> push(null)
                BINPERSID -> push(persistentStorage(pop()))
                REDUCE -> {
                    val arguments = pop()
                    push(call(pop(), arguments))
                }
                SETITEM -> {
                    val value = pop()
                    val key = pop()
                    dictionary().entries[key] = value
                }
                SETITEMS -> {
                    val items = popToMark()
                    val dictionary = dictionary()
                    for (index in items.indices step 2) dictionary.entries[items[index]] = items[index + 1]
                }
                // The state of an OrderedDict is its metadata, which a state dict doesn't need.
                BUILD -> discard(1)
                STOP -> return pop()
                else -> throw UnsupportedModelException("pickle opcode 0x${opcode.toString(16)}")
            }
        }
    }

    private fun push(value: Any?) {
        stack += value
    }

    private fun pop(): Any? = pop(1).single()

    private fun pop(count: Int): List<Any?> = stack.subList(stack.size - count, stack.size).toList().also {
        discard(count)
    }

    private fun popToMark(): List<Any?> = pop(stack.size - stack.lastIndexOf(Mark) - 1).also { discard(1) }

    private fun discard(count: Int) {
        stack.subList(stack.size - count, stack.size).clear()
    }

    private fun dictionary(): PickleDict =
        stack.last() as? PickleDict ?: throw UnsupportedModelException("item set on a non-dict")

    private fun line(): String {
        var end = data.position()
        while (data.get(end) != NEWLINE) end++
        val bytes = ByteArray(end - data.position()).also { data.get(it) }
        data.get()
        return bytes.decodeToString()
    }

    private fun global(module: String, name: String): Global {
        if (module to name !in allowedGlobals) throw UnsupportedModelException("pickle global $module.$name")
        return Global(module, name)
    }

    private fun persistentStorage(id: Any?): StorageReference {
        val parts = id as? List<*>
        val kind = parts?.getOrNull(1) as? Global
        val key = parts?.getOrNull(2) as? String
        if (parts?.firstOrNull() != "storage" || kind == null || key == null) {
            throw UnsupportedModelException("pickle persistent id $id")
        }
        return StorageReference(kind.name, key)
    }

    private fun call(function: Any?, arguments: Any?): Any {
        val global = function as? Global ?: throw UnsupportedModelException("pickle call of a non-global")
        val values = arguments as? List<*> ?: throw UnsupportedModelException("pickle call without arguments")
        return when (global.name) {
            "OrderedDict" -> PickleDict()
            "_rebuild_tensor_v2" -> TensorReference(
                storage = values[0] as StorageReference,
                offset = values[1] as Int,
                shape = (values[2] as List<*>).map { it as Int },
                strides = (values[3] as List<*>).map { it as Int },
            )
            else -> throw UnsupportedModelException("pickle call of ${global.module}.${global.name}")
        }
    }

    private companion object {
        const val NEWLINE = '\n'.code.toByte()
        const val PROTO = 0x80
        const val GLOBAL = 0x63
        const val BINPUT = 0x71
        const val LONG_BINPUT = 0x72
        const val BINGET = 0x68
        const val LONG_BINGET = 0x6a
        const val EMPTY_TUPLE = 0x29
        const val EMPTY_DICT = 0x7d
        const val MARK = 0x28
        const val TUPLE = 0x74
        const val TUPLE1 = 0x85
        const val TUPLE2 = 0x86
        const val TUPLE3 = 0x87
        const val BINUNICODE = 0x58
        const val BININT1 = 0x4b
        const val BININT2 = 0x4d
        const val BININT = 0x4a
        const val NEWFALSE = 0x89
        const val NEWTRUE = 0x88
        const val NONE = 0x4e
        const val BINPERSID = 0x51
        const val REDUCE = 0x52
        const val SETITEM = 0x73
        const val SETITEMS = 0x75
        const val BUILD = 0x62
        const val STOP = 0x2e
    }
}
