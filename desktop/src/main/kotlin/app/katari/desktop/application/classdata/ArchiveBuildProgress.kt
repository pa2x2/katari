package app.katari.desktop.application.classdata

/**
 * How far the JVM building an archive from [collection] has come, from what it logs with [LOG_OPTION]: it loads the
 * list's classes, links the lambdas of those with resolved entries, and then writes the archive in stages. Each part's
 * share is the time it took of a build. The log's wording is the JVM's own, so where a later JVM changes it the
 * progress only stands still.
 */
internal class ArchiveBuildProgress(collection: ClassList, private val onProgress: (Float) -> Unit) {
    private val classCount = collection.classCount
    private val lambdaCount = (collection.resolvedClassCount * LAMBDAS_PER_RESOLVED_CLASS).toInt()
    private var classes = 0
    private var lambdas = 0
    private var progress = 0f

    fun onLogLine(line: String) {
        val source = line.indexOf(LOADED_FROM)
        val reached = if (source < 0) {
            STAGES.firstOrNull { (stage, _) -> line.startsWith(stage) }?.second ?: return
        } else {
            // Only a hidden class, as a lambda's is, has its address in its name
            if (line.lastIndexOf(HIDDEN_CLASS_ADDRESS, source) >= 0) lambdas++ else classes++
            CLASSES_SHARE * shareOf(classCount, classes) + LAMBDAS_SHARE * shareOf(lambdaCount, lambdas)
        }
        if (reached <= progress) return
        progress = reached
        onProgress(reached)
    }

    // A list from runs that were still going has no lambdas to link
    private fun shareOf(all: Int, done: Int): Float = if (all == 0) 0f else (done.toFloat() / all).coerceAtMost(1f)

    companion object {
        /** Without decorations, so a line starts with its message. */
        const val LOG_OPTION = "-Xlog:class+load=info,cds=info,aot=info:stdout:none"

        private const val LOADED_FROM = " source: "
        private const val HIDDEN_CLASS_ADDRESS = "/0x"

        // The list doesn't say how many lambdas a build links; the app's own builds came to about this
        private const val LAMBDAS_PER_RESOLVED_CLASS = 0.53f

        private const val CLASSES_SHARE = 0.58f
        private const val LAMBDAS_SHARE = 0.18f

        private val STAGES = listOf(
            "Rewriting and linking classes ..." to 0.76f,
            "Gathering classes and symbols" to 0.79f,
            "Sorting symbols" to 0.84f,
            "Allocating RW objects" to 0.92f,
            "Relocating embedded pointers" to 0.94f,
            "Dumping symbol table" to 0.98f,
        )
    }
}
