package app.katari.gradle.platformparity

internal data class PlatformFinding(
    val relativePath: String,
    val lineNumber: Int,
    val reason: String,
    /** What a line of [PlatformExceptions] says to except this finding; null where the rule has no exceptions. */
    val subject: String? = null,
)
