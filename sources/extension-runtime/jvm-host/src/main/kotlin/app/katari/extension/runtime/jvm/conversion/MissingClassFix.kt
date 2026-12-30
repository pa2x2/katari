package app.katari.extension.runtime.jvm.conversion

import org.objectweb.asm.Opcodes
import org.objectweb.asm.Type
import org.objectweb.asm.tree.AbstractInsnNode
import org.objectweb.asm.tree.ClassNode
import org.objectweb.asm.tree.FieldInsnNode
import org.objectweb.asm.tree.InsnList
import org.objectweb.asm.tree.InsnNode
import org.objectweb.asm.tree.InvokeDynamicInsnNode
import org.objectweb.asm.tree.LdcInsnNode
import org.objectweb.asm.tree.MethodInsnNode
import org.objectweb.asm.tree.MethodNode
import org.objectweb.asm.tree.MultiANewArrayInsnNode
import org.objectweb.asm.tree.TypeInsnNode
import org.objectweb.asm.tree.VarInsnNode
import org.objectweb.asm.tree.analysis.Analyzer
import org.objectweb.asm.tree.analysis.BasicInterpreter
import org.objectweb.asm.tree.analysis.BasicValue
import org.objectweb.asm.tree.analysis.Frame

/**
 * Keeps the JVM's verifier from loading classes neither the apk nor the app has. Extensions skip library members the
 * app lacks, and ART fails only when code naming a missing class runs, but the JVM's verifier loads a class to check a
 * value against another one and fails the whole class.
 *
 * Each operand the verifier would check by loading a missing class is cast to the type its instruction takes, with the
 * operands above it stored in locals and loaded back. The cast passes `null` and fails only where ART fails too.
 */
internal class MissingClassFix(private val hierarchy: ClassHierarchy) {

    fun apply(node: ClassNode) {
        node.methods.filter { it.instructions.size() > 0 && it.namesMissingClass() }.forEach { fix(node.name, it) }
    }

    private fun fix(owner: String, method: MethodNode) {
        // ART skips a catch whose class it can't resolve
        method.tryCatchBlocks.removeIf { block -> block.type?.let(hierarchy::isMissing) == true }
        // The sizes in dex2jar's classes can be too small: ASM computes them from frames, which those classes don't have
        val frames = Analyzer(TypeTracking(hierarchy)).analyzeAndComputeMaxs(owner, method)
        val instructions = method.instructions.toArray()
        val spillStart = method.maxLocals
        instructions.forEachIndexed { index, instruction ->
            val frame = frames[index] ?: return@forEachIndexed
            val expected = operandTypes(instruction, owner, method) ?: return@forEachIndexed
            val firstOperand = frame.stackSize - expected.size
            val casts = expected.mapIndexed { offset, type ->
                type?.takeIf { needsCast(frame.getStack(firstOperand + offset), it) }
            }
            val deepest = casts.indexOfFirst { it != null }
            if (deepest < 0) return@forEachIndexed
            val operands = (deepest..casts.lastIndex).map { frame.getStack(firstOperand + it) to casts[it] }
            method.instructions.insertBefore(instruction, recast(operands, spillStart))
        }
    }

    private fun recast(operands: List<Pair<BasicValue, Type?>>, firstLocal: Int): InsnList {
        val result = InsnList()
        if (operands.size == 1) {
            result.add(TypeInsnNode(Opcodes.CHECKCAST, operands.single().second!!.internalName))
            return result
        }
        val locals = operands.runningFold(firstLocal) { local, (value, _) -> local + value.size }
        operands.indices.reversed().forEach {
            result.add(VarInsnNode(operands[it].first.opcode(Opcodes.ISTORE), locals[it]))
        }
        operands.forEachIndexed { index, (value, cast) ->
            result.add(VarInsnNode(value.opcode(Opcodes.ILOAD), locals[index]))
            cast?.let { result.add(TypeInsnNode(Opcodes.CHECKCAST, it.internalName)) }
        }
        return result
    }

    private fun BasicValue.opcode(intOpcode: Int): Int = type.getOpcode(intOpcode)

    /** Deepest operand first; `null` for an operand whose class the verifier doesn't check. */
    private fun operandTypes(instruction: AbstractInsnNode, owner: String, method: MethodNode): List<Type?>? =
        when (instruction) {
            is MethodInsnNode -> {
                val receiver = when {
                    instruction.opcode == Opcodes.INVOKESTATIC -> emptyList()
                    instruction.name == CONSTRUCTOR -> listOf(null)
                    instruction.opcode == Opcodes.INVOKESPECIAL -> listOf(Type.getObjectType(owner))
                    else -> listOf(Type.getObjectType(instruction.owner))
                }
                receiver + Type.getArgumentTypes(instruction.desc)
            }
            is InvokeDynamicInsnNode -> Type.getArgumentTypes(instruction.desc).toList()
            is FieldInsnNode -> when (instruction.opcode) {
                Opcodes.GETFIELD -> listOf(Type.getObjectType(instruction.owner))
                Opcodes.PUTFIELD -> listOf(Type.getObjectType(instruction.owner), Type.getType(instruction.desc))
                Opcodes.PUTSTATIC -> listOf(Type.getType(instruction.desc))
                else -> null
            }
            is InsnNode -> when (instruction.opcode) {
                Opcodes.ARETURN -> listOf(Type.getReturnType(method.desc))
                Opcodes.ATHROW -> listOf(THROWABLE)
                else -> null
            }
            else -> null
        }

    private fun needsCast(value: BasicValue, expected: Type): Boolean {
        if (!expected.isReference()) return false
        val actual = value.type ?: return false
        return actual != BasicInterpreter.NULL_TYPE && !verifiesWithout(actual, expected)
    }

    private fun verifiesWithout(actual: Type, expected: Type): Boolean {
        if (actual == expected) return true
        if (expected.sort == Type.ARRAY) {
            if (actual.sort != Type.ARRAY) return false
            val actualElement = actual.oneDimensionLess()
            val expectedElement = expected.oneDimensionLess()
            if (!actualElement.isReference() || !expectedElement.isReference()) {
                return actualElement == expectedElement
            }
            return verifiesWithout(actualElement, expectedElement)
        }
        val name = expected.internalName
        return when {
            name == OBJECT -> true
            hierarchy.isMissing(name) -> false
            hierarchy.isInterface(name) -> true
            else -> actual.sort == Type.OBJECT && !hierarchy.isMissing(actual.internalName) &&
                hierarchy.isSubclass(actual.internalName, name)
        }
    }

    private fun MethodNode.namesMissingClass(): Boolean {
        val method = Type.getMethodType(desc)
        if ((method.argumentTypes + method.returnType).any { it.namesMissingClass() }) return true
        if (tryCatchBlocks.any { block -> block.type?.let(hierarchy::isMissing) == true }) return true
        return instructions.any { instruction ->
            when (instruction) {
                is TypeInsnNode -> Type.getObjectType(instruction.desc).namesMissingClass()
                is FieldInsnNode -> hierarchy.isMissing(instruction.owner) ||
                    Type.getType(instruction.desc).namesMissingClass()
                is MethodInsnNode -> Type.getObjectType(instruction.owner).namesMissingClass() ||
                    Type.getMethodType(instruction.desc).namesMissingClass()
                is InvokeDynamicInsnNode -> Type.getMethodType(instruction.desc).namesMissingClass()
                is MultiANewArrayInsnNode -> Type.getType(instruction.desc).namesMissingClass()
                is LdcInsnNode -> (instruction.cst as? Type)?.namesMissingClass() == true
                else -> false
            }
        }
    }

    private fun Type.namesMissingClass(): Boolean = when (sort) {
        Type.METHOD -> (argumentTypes + returnType).any { it.namesMissingClass() }
        Type.ARRAY -> elementType.namesMissingClass()
        Type.OBJECT -> hierarchy.isMissing(internalName)
        else -> false
    }

    // Merges classes as FrameComputingWriter does, so their types are the ones the written frames give the verifier.
    // Differing arrays merge to Object here, which only adds casts that pass.
    private class TypeTracking(private val hierarchy: ClassHierarchy) : BasicInterpreter(Opcodes.ASM9) {

        override fun newValue(type: Type?): BasicValue? =
            if (type?.isReference() == true) BasicValue(type) else super.newValue(type)

        override fun binaryOperation(insn: AbstractInsnNode, value1: BasicValue, value2: BasicValue): BasicValue? {
            if (insn.opcode != Opcodes.AALOAD) return super.binaryOperation(insn, value1, value2)
            val array = value1.type
            return when {
                array == NULL_TYPE -> value1
                array.sort == Type.ARRAY -> newValue(array.oneDimensionLess())
                else -> newValue(OBJECT_TYPE)
            }
        }

        override fun merge(value1: BasicValue, value2: BasicValue): BasicValue {
            if (value1 == value2) return value1
            if (!value1.isReference || !value2.isReference) return BasicValue.UNINITIALIZED_VALUE
            if (value1.type == NULL_TYPE) return value2
            if (value2.type == NULL_TYPE) return value1
            if (value1.type.sort != Type.OBJECT || value2.type.sort != Type.OBJECT) return BasicValue(OBJECT_TYPE)
            return BasicValue(
                Type.getObjectType(hierarchy.commonSuperClass(value1.type.internalName, value2.type.internalName)),
            )
        }
    }

    private companion object {
        const val CONSTRUCTOR = "<init>"
        const val OBJECT = "java/lang/Object"
        val OBJECT_TYPE: Type = Type.getObjectType(OBJECT)
        val THROWABLE: Type = Type.getObjectType("java/lang/Throwable")

        fun Type.isReference(): Boolean = sort == Type.OBJECT || sort == Type.ARRAY

        fun Type.oneDimensionLess(): Type = Type.getType(descriptor.substring(1))
    }
}
