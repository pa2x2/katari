package app.katari.gradle.jetbrainsruntime

/**
 * A JCEF version split where JetBrains' builds of one JCEF differ: [release] is everything up to the API version (CEF
 * and its commit, Chromium, the API), which a published JCEF API shares with every runtime build of the same JCEF, and
 * [branch] and [build] order those builds. 150.0.14-g7c1aa68-chromium-150.0.7871.129-api-1.21-263-b17 is release
 * 150.0.14-g7c1aa68-chromium-150.0.7871.129-api-1.21, branch 263, build 17.
 */
internal data class JcefApiRelease(val release: String, val branch: Int, val build: Int) {

    companion object {
        private val PATTERN = Regex("""(.+-api-[\d.]+)-(\d+)-b(\d+)""")

        /** Null for a version without a numbered branch and build, such as a dev build's `-dev-b941`. */
        fun of(version: String): JcefApiRelease? = PATTERN.matchEntire(version)?.destructured
            ?.let { (release, branch, build) -> JcefApiRelease(release, branch.toInt(), build.toInt()) }
    }
}
