package app.katari.extension.runtime.jvm.conversion

import app.katari.extension.runtime.jvm.apk.ApkManifest
import app.katari.extension.runtime.jvm.apk.DesktopExtensionPackage
import io.kotest.matchers.collections.shouldContainExactly
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.objectweb.asm.ClassWriter
import org.objectweb.asm.Opcodes
import java.nio.file.Path
import java.util.concurrent.Callable
import java.util.concurrent.CyclicBarrier
import java.util.concurrent.Executors
import java.util.zip.ZipFile
import kotlin.io.path.listDirectoryEntries
import kotlin.io.path.name

class ConvertedJarCacheTest {

    @TempDir
    lateinit var directory: Path

    // 2026-12-22: crash screens of one crash converted an extension at once through the same temporary file, and the jar
    // they left failed the extension at every later start. A cache each stands for the processes, which share no lock.
    @Test
    fun `processes converting the same apk at once leave one whole jar`() {
        val names = List(CLASSES) { "Plain$it" }
        val apk = directory.resolve("extension.apk").also { writeDexedApk(it, names.map(::plainClass)) }
        val extension = DesktopExtensionPackage(apk.toFile(), manifest(), signatures = null)

        repeat(ROUNDS) { round ->
            val root = directory.resolve("jars-$round")
            val start = CyclicBarrier(PROCESSES)
            val conversion = Callable {
                start.await()
                ConvertedJarCache(root).jarOf(extension)
            }
            val processes = Executors.newFixedThreadPool(PROCESSES)
            val jars = try {
                processes.invokeAll(List(PROCESSES) { conversion }).map { it.get() }
            } finally {
                processes.shutdown()
            }

            val jar = jars.distinct().single()
            ZipFile(jar.toFile()).use { zip ->
                val whole = zip.entries().asSequence().filter { zip.getInputStream(it).readBytes().isNotEmpty() }
                whole.map { it.name }.sorted().toList() shouldContainExactly names.map { "$it.class" }.sorted()
            }
            jar.parent.listDirectoryEntries().map { it.name } shouldContainExactly listOf(jar.name)
        }
    }

    private fun plainClass(name: String): Pair<String, ByteArray> {
        val writer = ClassWriter(0)
        writer.visit(Opcodes.V1_8, Opcodes.ACC_PUBLIC, name, null, "java/lang/Object", null)
        writer.visitEnd()
        return name to writer.toByteArray()
    }

    private fun manifest() = ApkManifest(
        packageName = "app.katari.test",
        versionCode = 1,
        versionName = null,
        features = emptySet(),
        label = null,
        applicationName = null,
        iconResourceId = 0,
        metaData = null,
    )

    private companion object {
        const val CLASSES = 200
        const val PROCESSES = 4
        const val ROUNDS = 5
    }
}
