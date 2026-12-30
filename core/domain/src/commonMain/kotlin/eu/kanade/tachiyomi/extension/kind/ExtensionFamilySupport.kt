package eu.kanade.tachiyomi.extension.kind

import dev.icerock.moko.resources.StringResource

/**
 * A family of extensions the platform runs, named [title], and the versions of the [library] they're built with that it
 * runs.
 */
data class ExtensionFamilySupport(
    val title: StringResource,
    val library: String,
    val libVersionRanges: List<LibVersionRange>,
)

/**
 * Library versions as people read them: `major.minor`, or `major` for libraries numbered that way, with consecutive ones
 * as a range (`5.0–5.2`) and a release candidate by its name (`18-rc1`).
 */
data class LibVersionRange(
    val text: String,
    /** The library's version isn't released yet and [text] has no name to tell it by, so it has to be said beside it. */
    val isUnnamedPreRelease: Boolean,
)
