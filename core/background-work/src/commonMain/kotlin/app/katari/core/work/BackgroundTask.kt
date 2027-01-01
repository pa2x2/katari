package app.katari.core.work

/**
 * What work of one kind does, bound into a map by the kind. Each run gets a task of its own.
 */
fun interface BackgroundTask {
    /** Runs the work once. Throwing ends it as [WorkOutcome.Failed]. */
    suspend fun run(run: BackgroundRun): WorkOutcome
}

/** One run of a work. */
interface BackgroundRun {
    /** The work's id; a schedule's runs share one. */
    val id: String

    /** How many times the work ran before, 0 on its first run. */
    val attempt: Int

    val input: Map<String, String>

    /**
     * Tells the platform that the run may take long and that the user should see it: one that would stop a run in the
     * background shows the kind's notification and lets it go on. Does nothing where no run is stopped.
     */
    suspend fun goForeground()
}
