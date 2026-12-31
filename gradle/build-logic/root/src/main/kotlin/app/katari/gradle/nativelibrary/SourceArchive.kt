package app.katari.gradle.nativelibrary

import app.katari.gradle.download.PinnedFile
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import java.io.File
import java.io.Serializable

/** The [pinned] release of a project a native library builds from, whose folder CMake gets as [cmakeVariable]. */
class SourceArchive(
    @get:Input val cmakeVariable: String,
    @get:Internal val pinned: PinnedFile,
) : Serializable {

    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    val file: File get() = pinned.file
}
