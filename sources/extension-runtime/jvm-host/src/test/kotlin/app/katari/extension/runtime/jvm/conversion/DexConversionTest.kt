package app.katari.extension.runtime.jvm.conversion

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.objectweb.asm.ClassWriter
import org.objectweb.asm.Label
import org.objectweb.asm.MethodVisitor
import org.objectweb.asm.Opcodes
import java.lang.invoke.MethodHandles
import java.lang.invoke.MethodType
import java.net.URLClassLoader
import java.nio.file.Path

class DexConversionTest {

    @TempDir
    lateinit var directory: Path

    // Keiyoushi's builds of 2026-11 pick a browser for their request headers into one variable from two sibling
    // classes on three branches, then call the classes' superclass on it. dex2jar's frames merged a class with its own
    // superclass to the superclass's superclass, so the variable was an Object there and the converted class failed
    // verification the first time a source built its client, taking every such extension down. The apk is dexed here
    // from classes of that shape; loading the converted class verifies it.
    @Test
    fun `a variable holding either of two sibling classes keeps their superclass's type`() {
        val apk = apkOf(
            browserClass(),
            browserSubclass("Chrome"),
            browserSubclass("Firefox"),
            pickerClass(branches = listOf("Chrome", "Firefox", "Chrome")),
        )
        val jar = directory.resolve("extension.jar")

        DexConversion.convert(apk.toFile(), jar)

        URLClassLoader(arrayOf(jar.toUri().toURL()), ClassLoader.getPlatformClassLoader()).use { loader ->
            val pick = loader.loadClass(PICKER).getMethod("pick", Int::class.javaPrimitiveType)
            (0..2).map { pick.invoke(null, it) } shouldBe listOf("Chrome", "Firefox", "Chrome")
        }
    }

    // Keiyoushi's builds of 2026-12 call Enum.name() on SManga.contentRating only when the app has it. The JVM's verifier
    // loaded the missing class anyway and failed the whole class, so refreshing such a source failed on desktop.
    @Test
    fun `a class runs while its code that names a class the app lacks doesn't`() {
        val apk = apkOf(libraryInterface(), ratingErrorClass(), readerClass())
        val jar = directory.resolve("extension.jar")

        DexConversion.convert(apk.toFile(), jar)

        URLClassLoader(arrayOf(jar.toUri().toURL()), ClassLoader.getPlatformClassLoader()).use { loader ->
            // Reflection would load the parameter classes of every method, RatedError's among them
            val describe = MethodHandles.publicLookup().findStatic(
                loader.loadClass(READER),
                "describe",
                MethodType.methodType(String::class.java, loader.loadClass(LIBRARY), Boolean::class.javaPrimitiveType),
            )
            describe.invokeWithArguments(null, false) shouldBe "unsupported"
        }
    }

    private fun apkOf(vararg classes: Pair<String, ByteArray>): Path =
        directory.resolve("extension.apk").also { writeDexedApk(it, classes.asList()) }

    /** `abstract class Browser { abstract fun name(): String }` */
    private fun browserClass(): Pair<String, ByteArray> = BROWSER to classBytes(BROWSER, Opcodes.ACC_ABSTRACT, OBJECT) {
        visitMethod(Opcodes.ACC_PUBLIC or Opcodes.ACC_ABSTRACT, "name", NAME_DESCRIPTOR, null, null).visitEnd()
    }

    /** `object <name> : Browser() { override fun name() = "<name>" }` */
    private fun browserSubclass(name: String): Pair<String, ByteArray> =
        name to classBytes(name, Opcodes.ACC_FINAL, BROWSER) {
            visitField(Opcodes.ACC_PUBLIC or Opcodes.ACC_STATIC or Opcodes.ACC_FINAL, INSTANCE, "L$name;", null, null)
                .visitEnd()
            code(Opcodes.ACC_STATIC, "<clinit>", "()V") {
                visitTypeInsn(Opcodes.NEW, name)
                visitInsn(Opcodes.DUP)
                visitMethodInsn(Opcodes.INVOKESPECIAL, name, "<init>", "()V", false)
                visitFieldInsn(Opcodes.PUTSTATIC, name, INSTANCE, "L$name;")
                visitInsn(Opcodes.RETURN)
            }
            code(Opcodes.ACC_PUBLIC, "name", NAME_DESCRIPTOR) {
                visitLdcInsn(name)
                visitInsn(Opcodes.ARETURN)
            }
        }

    /** `fun pick(x: Int): String`: the name of the [branches] object at x as a Browser, the last one past the end. */
    private fun pickerClass(branches: List<String>): Pair<String, ByteArray> =
        PICKER to classBytes(PICKER, Opcodes.ACC_FINAL, OBJECT) {
            code(Opcodes.ACC_PUBLIC or Opcodes.ACC_STATIC, "pick", "(I)Ljava/lang/String;") {
                val picked = Label()
                branches.forEachIndexed { index, branch ->
                    val next = Label()
                    val last = index == branches.lastIndex
                    if (!last) {
                        visitVarInsn(Opcodes.ILOAD, 0)
                        visitIntInsn(Opcodes.BIPUSH, index)
                        visitJumpInsn(Opcodes.IF_ICMPNE, next)
                    }
                    visitFieldInsn(Opcodes.GETSTATIC, branch, INSTANCE, "L$branch;")
                    visitVarInsn(Opcodes.ASTORE, 1)
                    if (!last) {
                        visitJumpInsn(Opcodes.GOTO, picked)
                        visitLabel(next)
                    }
                }
                visitLabel(picked)
                visitVarInsn(Opcodes.ALOAD, 1)
                visitMethodInsn(Opcodes.INVOKEVIRTUAL, BROWSER, "name", NAME_DESCRIPTOR, false)
                visitInsn(Opcodes.ARETURN)
            }
        }

    /** `interface Library { fun rating(): Rating }` */
    private fun libraryInterface(): Pair<String, ByteArray> {
        val writer = ClassWriter(0)
        writer.visit(
            Opcodes.V1_8,
            Opcodes.ACC_PUBLIC or Opcodes.ACC_INTERFACE or Opcodes.ACC_ABSTRACT,
            LIBRARY,
            null,
            OBJECT,
            null,
        )
        writer.visitMethod(
            Opcodes.ACC_PUBLIC or Opcodes.ACC_ABSTRACT,
            "rating",
            "()L$MISSING_ENUM;",
            null,
            null,
        ).visitEnd()
        writer.visitEnd()
        return LIBRARY to writer.toByteArray()
    }

    /** `class RatedError : Exception(), RatingSource` */
    private fun ratingErrorClass(): Pair<String, ByteArray> =
        RATED_ERROR to classBytes(RATED_ERROR, 0, EXCEPTION, listOf(MISSING_INTERFACE)) {}

    /**
     * `fun describe(library: Library, supported: Boolean): String = if (!supported) "unsupported" else try {
     * library.rating().name } catch (_: RatingError) { "caught" }`,
     * `fun fail(error: RatedError): Nothing = throw error` and
     * `fun check(library: Library) = try { library.rating() } catch (e: Exception) { throw Exception("unrated", e) }`,
     * whose deepest stack is in its catch: ASM counts that one short in dex2jar's classes, as they have no frames, so
     * StreamingCommunity's build of 2026-12 couldn't be converted.
     */
    private fun readerClass(): Pair<String, ByteArray> = READER to classBytes(READER, Opcodes.ACC_FINAL, OBJECT) {
        code(Opcodes.ACC_PUBLIC or Opcodes.ACC_STATIC, "fail", "(L$RATED_ERROR;)V") {
            visitVarInsn(Opcodes.ALOAD, 0)
            visitInsn(Opcodes.ATHROW)
        }
        code(Opcodes.ACC_PUBLIC or Opcodes.ACC_STATIC, "check", "(L$LIBRARY;)V") {
            val tryStart = Label()
            val tryEnd = Label()
            val handler = Label()
            visitTryCatchBlock(tryStart, tryEnd, handler, EXCEPTION)
            visitLabel(tryStart)
            visitVarInsn(Opcodes.ALOAD, 0)
            visitMethodInsn(Opcodes.INVOKEINTERFACE, LIBRARY, "rating", "()L$MISSING_ENUM;", true)
            visitInsn(Opcodes.POP)
            visitLabel(tryEnd)
            visitInsn(Opcodes.RETURN)
            visitLabel(handler)
            visitVarInsn(Opcodes.ASTORE, 1)
            visitTypeInsn(Opcodes.NEW, EXCEPTION)
            visitInsn(Opcodes.DUP)
            visitLdcInsn("unrated")
            visitVarInsn(Opcodes.ALOAD, 1)
            visitMethodInsn(
                Opcodes.INVOKESPECIAL,
                EXCEPTION,
                "<init>",
                "(Ljava/lang/String;Ljava/lang/Throwable;)V",
                false,
            )
            visitInsn(Opcodes.ATHROW)
        }
        code(Opcodes.ACC_PUBLIC or Opcodes.ACC_STATIC, "describe", "(L$LIBRARY;Z)Ljava/lang/String;") {
            val supported = Label()
            val tryStart = Label()
            val tryEnd = Label()
            val handler = Label()
            visitTryCatchBlock(tryStart, tryEnd, handler, MISSING_EXCEPTION)
            visitVarInsn(Opcodes.ILOAD, 1)
            visitJumpInsn(Opcodes.IFNE, supported)
            visitLdcInsn("unsupported")
            visitInsn(Opcodes.ARETURN)
            visitLabel(supported)
            visitLabel(tryStart)
            visitVarInsn(Opcodes.ALOAD, 0)
            visitMethodInsn(Opcodes.INVOKEINTERFACE, LIBRARY, "rating", "()L$MISSING_ENUM;", true)
            visitMethodInsn(Opcodes.INVOKEVIRTUAL, "java/lang/Enum", "name", NAME_DESCRIPTOR, false)
            visitLabel(tryEnd)
            visitInsn(Opcodes.ARETURN)
            visitLabel(handler)
            visitInsn(Opcodes.POP)
            visitLdcInsn("caught")
            visitInsn(Opcodes.ARETURN)
        }
    }

    private fun classBytes(
        name: String,
        access: Int,
        superName: String,
        interfaces: List<String> = emptyList(),
        body: ClassWriter.() -> Unit,
    ): ByteArray {
        // Without frames, which dex doesn't keep. ASM counts the stack right without them only up to Java 6.
        val writer = ClassWriter(ClassWriter.COMPUTE_MAXS)
        writer.visit(Opcodes.V1_6, Opcodes.ACC_PUBLIC or access, name, null, superName, interfaces.toTypedArray())
        writer.code(Opcodes.ACC_PUBLIC, "<init>", "()V") {
            visitVarInsn(Opcodes.ALOAD, 0)
            visitMethodInsn(Opcodes.INVOKESPECIAL, superName, "<init>", "()V", false)
            visitInsn(Opcodes.RETURN)
        }
        writer.body()
        writer.visitEnd()
        return writer.toByteArray()
    }

    private fun ClassWriter.code(
        access: Int,
        name: String,
        descriptor: String,
        instructions: MethodVisitor.() -> Unit,
    ) {
        val method = visitMethod(access, name, descriptor, null, null)
        method.visitCode()
        method.instructions()
        method.visitMaxs(0, 0)
        method.visitEnd()
    }

    private companion object {
        const val BROWSER = "Browser"
        const val PICKER = "Picker"
        const val LIBRARY = "Library"
        const val READER = "Reader"
        const val MISSING_ENUM = "Rating"
        const val MISSING_EXCEPTION = "RatingError"
        const val MISSING_INTERFACE = "RatingSource"
        const val RATED_ERROR = "RatedError"
        const val EXCEPTION = "java/lang/Exception"
        const val OBJECT = "java/lang/Object"
        const val INSTANCE = "INSTANCE"
        const val NAME_DESCRIPTOR = "()Ljava/lang/String;"
    }
}
