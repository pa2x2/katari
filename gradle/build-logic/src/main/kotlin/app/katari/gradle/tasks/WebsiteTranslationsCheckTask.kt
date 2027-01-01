package app.katari.gradle.tasks

import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.TaskAction
import org.gradle.process.ExecOperations
import javax.inject.Inject

/**
 * Runs the website's own check of its translations, as rewording a label of the app can leave the website with the old
 * one. Building the apps doesn't take Node.js, so without it the check is left to CI, which builds the website.
 */
abstract class WebsiteTranslationsCheckTask : DefaultTask() {

    @get:Internal
    abstract val website: DirectoryProperty

    @get:Inject
    abstract val execOperations: ExecOperations

    @TaskAction
    fun check() {
        if (!nodeRunsTypeScript()) {
            logger.warn("Skipped: comparing the website's translations with the app's texts takes Node.js 24 or newer.")
            return
        }
        val result = execOperations.exec {
            workingDir(website)
            commandLine("node", "scripts/check-translations.ts")
            isIgnoreExitValue = true
        }
        if (result.exitValue != 0) {
            throw GradleException(
                "The website's translations don't fit the app's texts or their English, as listed above.",
            )
        }
    }

    private fun nodeRunsTypeScript(): Boolean = try {
        execOperations.exec {
            commandLine("node", "--eval", "process.exit(process.features.typescript ? 0 : 1)")
            isIgnoreExitValue = true
        }.exitValue == 0
    } catch (_: GradleException) {
        // Node.js isn't installed
        false
    }
}
