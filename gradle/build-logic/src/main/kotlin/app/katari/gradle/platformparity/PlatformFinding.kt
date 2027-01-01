package app.katari.gradle.platformparity

internal data class PlatformFinding(
    val relativePath: String,
    val lineNumber: Int,
    val reason: String,
)
