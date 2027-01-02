package app.katari.core.work.workmanager

import androidx.work.Data

/**
 * A worker class of an earlier version. WorkManager keeps the class's name with the work queued under it, through
 * updates of the app too, so this tells what that work is now.
 */
fun interface RetiredWorker {
    /** The work queued with [data] and [tags]; null when nothing can be made of it. */
    fun read(data: Data, tags: Set<String>): RetiredWork?

    /**
     * The kind its waiting work counts as, when something asks for the waiting work of a kind and its tags don't name
     * it.
     */
    val queuedKind: String?
        get() = null

    /** As much of its waiting work's input as [tags] tell. */
    fun queuedInput(tags: Set<String>): Map<String, String> = emptyMap()

    /** When its waiting work was added, as far as [tags] tell. */
    fun queuedAt(tags: Set<String>): Long? = null
}

/** What work queued under a [RetiredWorker] runs: the task of [kind] with [input]. */
data class RetiredWork(val kind: String, val input: Map<String, String> = emptyMap())

/** Every [RetiredWorker] by its class's full name, which must stay as it was released. */
class RetiredWorkers(private val byClassName: Map<String, RetiredWorker>) {
    operator fun get(className: String): RetiredWorker? = byClassName[className]

    /** The one among [tags], which hold the class's name. */
    internal fun among(tags: Set<String>): RetiredWorker? = tags.firstNotNullOfOrNull(byClassName::get)

    internal fun classNamesOf(kind: String): Set<String> = byClassName.filterValues { it.queuedKind == kind }.keys
}
