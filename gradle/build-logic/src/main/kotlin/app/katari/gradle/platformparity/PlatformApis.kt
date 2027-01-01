package app.katari.gradle.platformparity

import java.io.File

/**
 * The names from outside the repository that each platform's code can use, as `indexPlatformApis` writes them. The
 * repository's own declarations aren't here: the checks read them from the sources, so editing a source file leaves
 * the index up to date.
 *
 * [androidStandIns] are the stand-ins for the Android API and the stub of `android.jar` behind them. Code of the
 * platforms other than Android sees them in the modules whose shared code compiles against the Android API (D063);
 * everywhere else there an Android class stays unavailable.
 */
internal data class PlatformApis(
    val platforms: Map<Platform, PlatformApiNames>,
    val androidStandIns: PlatformApiNames,
) {
    fun write(file: File) {
        file.bufferedWriter().use { writer ->
            sections().forEach { (section, names) ->
                writer.appendLine("$SECTION_PREFIX$section")
                names.write(writer)
            }
        }
    }

    private fun sections() =
        platforms.map { (platform, names) -> platform.name to names } + (ANDROID_STAND_INS to androidStandIns)

    companion object {
        fun read(file: File): PlatformApis {
            val sections = mutableMapOf<String, MutableList<String>>()
            var section = mutableListOf<String>()
            file.forEachLine { line ->
                if (line.startsWith(SECTION_PREFIX)) {
                    section = sections.getOrPut(line.removePrefix(SECTION_PREFIX), ::mutableListOf)
                } else {
                    section += line
                }
            }
            val names = sections.mapValues { PlatformApiNames.read(it.value) }
            return PlatformApis(
                platforms = (names - ANDROID_STAND_INS).mapKeys { Platform(it.key) },
                androidStandIns = names.getValue(ANDROID_STAND_INS),
            )
        }

        private const val SECTION_PREFIX = "# "
        private const val ANDROID_STAND_INS = "android-stand-ins"
    }
}
