package app.katari.gradle.tasks

import app.katari.gradle.platformparity.platformSources
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.TaskAction
import java.io.File

abstract class MetroContributionVisibilityCheckTask : DefaultTask() {

    @get:Internal
    abstract val repositoryRoot: DirectoryProperty

    @TaskAction
    fun action() {
        val findings = checkMetroContributionVisibility(repositoryRoot.get().asFile.platformSources())
        if (findings.isEmpty()) return

        throw GradleException(
            "Metro contribution visibility check failed (${findings.size} findings):\n" +
                findings.joinToString("\n") { "- ${it.relativePath}:${it.lineNumber}: ${it.reason}" },
        )
    }
}
