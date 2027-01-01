package app.katari.gradle.platformparity

/*
 * A3. Background work is a `BackgroundTask` of shared code, which every platform's `BackgroundWork` runs, so a worker
 * of WorkManager's is work only Android gets. The one worker there is runs those tasks and belongs to the engine.
 */

internal fun backgroundWorkerFindings(codebase: PlatformCodebase): List<PlatformFinding> {
    return codebase.files
        .filter { it.platform != null && it.sourceSet.module.path != BACKGROUND_WORK_MODULE }
        .flatMap { file ->
            file.types
                .filter { type -> type.superTypes.any { it.substringAfterLast('.') in WORKER_CLASSES } }
                .map { type ->
                    PlatformFinding(
                        relativePath = file.relativePath,
                        lineNumber = file.lineNumberAt(type.offset),
                        reason = "${type.name ?: "An object"} is a WorkManager worker, which only Android runs; " +
                            "make it a BackgroundTask in shared code and enqueue it through BackgroundWork",
                    )
                }
        }
}

private const val BACKGROUND_WORK_MODULE = "core/background-work"

private val WORKER_CLASSES = setOf("CoroutineWorker", "Worker", "ListenableWorker", "RxWorker")
