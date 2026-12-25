package app.katari.gradle.uikit

import org.gradle.api.DefaultTask
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.tasks.Classpath
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.TaskAction
import org.gradle.workers.WorkerExecutor
import javax.inject.Inject

abstract class UiKitBoundaryCheckTask @Inject constructor(
    private val workerExecutor: WorkerExecutor,
) : DefaultTask() {

    @get:Internal
    abstract val repositoryRoot: DirectoryProperty

    /** The Kotlin compiler, for its parser. */
    @get:Classpath
    abstract val kotlinParserClasspath: ConfigurableFileCollection

    /** Every finding, one per line; the failure's message only shows the first ones. */
    @get:Internal
    abstract val report: RegularFileProperty

    @TaskAction
    fun check() {
        workerExecutor.classLoaderIsolation { classpath.from(kotlinParserClasspath) }
            .submit(UiKitBoundaryCheck::class.java) {
                repositoryRoot.set(this@UiKitBoundaryCheckTask.repositoryRoot)
                report.set(this@UiKitBoundaryCheckTask.report)
            }
    }
}
