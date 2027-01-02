package app.katari.gradle.desktoppackage

import app.katari.gradle.desktop.DesktopTarget
import org.gradle.api.GradleException
import java.io.Serializable

/**
 * The files in the jar of the library [group]:[name] that the app never reads on the system it is packaged for, which
 * the package leaves out: those whose whole path in the jar matches the regular expression [unused]. [needed] are files
 * beside them that the app does read.
 */
data class UnusedLibraryFiles(
    val group: String,
    val name: String,
    val unused: String,
    val needed: List<String>,
) : Serializable {

    /**
     * Which of [entries], the paths in the library's jar named [jarName], are left out. Fails when none is, or when
     * the jar would be left without one of [needed]: a version of the library that lays its jar out differently
     * would otherwise ship whole, or without what the app loads from it.
     */
    fun leftOutOf(jarName: String, entries: List<String>): Set<String> {
        val pattern = Regex(unused)
        val leftOut = entries.filterTo(mutableSetOf()) { pattern.matches(it) }
        if (leftOut.isEmpty()) {
            throw GradleException("Nothing in $jarName matches $unused, the files the package leaves out of it. $HINT")
        }
        val missing = needed - (entries - leftOut).toSet()
        if (missing.isNotEmpty()) {
            throw GradleException("The package's $jarName would lack $missing, which the app loads from it. $HINT")
        }
        return leftOut
    }

    companion object {
        private const val HINT = "Bring the library's entry in UnusedLibraryFiles.kt in line with the jar's layout."

        /** What the package for [target] leaves out of the app's libraries. */
        internal fun of(target: DesktopTarget): List<UnusedLibraryFiles> = listOf(
            // Libraries that carry their native code for every system they run on, of which the package is for one
            UnusedLibraryFiles(
                group = "androidx.sqlite",
                name = "sqlite-bundled-jvm",
                unused = "natives/(?!${target.underscored()}/).+",
                needed = listOf("natives/${target.underscored()}/${target.libraryFile("sqliteJni")}"),
            ),
            UnusedLibraryFiles(
                group = "io.github.pa2x2",
                name = "quickjs-kt-jvm",
                unused = "jni/(?!${target.underscored()}/).+",
                needed = listOf("jni/${target.underscored()}/${target.libraryFile("quickjs")}"),
            ),
            UnusedLibraryFiles(
                group = "com.squareup.zstd",
                name = "zstd-kmp-jvm",
                unused = "jni/(?!${target.zstdFolder}/(${Regex.escape(target.libraryFile("zstd-kmp"))})?$).+",
                needed = listOf("jni/${target.zstdFolder}/${target.libraryFile("zstd-kmp")}"),
            ),
            UnusedLibraryFiles(
                group = "net.java.dev.jna",
                name = "jna",
                unused = """com/sun/jna/(?!${target.jnaFolder}/)[^/]+/(lib)?jnidispatch\..+""",
                needed = listOf("com/sun/jna/${target.jnaFolder}/${target.libraryFile("jnidispatch")}"),
            ),
            // ICU's data for transliteration. Extensions compare and split text with the rest, such as the order of
            // letters and the dictionaries that find the words of languages written without spaces.
            UnusedLibraryFiles(
                group = "com.ibm.icu",
                name = "icu4j",
                unused = "com/ibm/icu/impl/data/icudata/translit/.+",
                needed = listOf(
                    "com/ibm/icu/impl/data/icudata/coll/root.res",
                    "com/ibm/icu/impl/data/icudata/coll/ucadata.icu",
                    "com/ibm/icu/impl/data/icudata/brkitr/cjdict.dict",
                    "com/ibm/icu/impl/data/icudata/brkitr/thaidict.dict",
                ),
            ),
        )

        // How SQLite and QuickJS name their builds
        private fun DesktopTarget.underscored() = libraryBuild.replace('-', '_')
    }
}
