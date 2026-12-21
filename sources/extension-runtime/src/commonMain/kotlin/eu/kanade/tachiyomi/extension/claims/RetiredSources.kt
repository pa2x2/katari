package eu.kanade.tachiyomi.extension.claims

import eu.kanade.tachiyomi.source.entry.UnifiedSource
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import java.util.Collections
import java.util.IdentityHashMap

/**
 * Sources the extensions let go of, waiting to be closed until the source manager no longer hands them out. The
 * source manager takes up what the loader publishes a moment later, and a source closed in between would still reach
 * callers, who would find it unable to answer. Kept by instance, as [unclaimedSources] tells them apart.
 */
internal class RetiredSources {

    private val retired = Collections.newSetFromMap(IdentityHashMap<UnifiedSource, Boolean>())

    fun retire(sources: Collection<UnifiedSource>) = synchronized(retired) { retired += sources }

    /** Closes every retired source [handedOut], what the source manager gives its callers now, doesn't hold. */
    fun closeAllBut(handedOut: Collection<UnifiedSource>) {
        val kept = Collections.newSetFromMap(IdentityHashMap<UnifiedSource, Boolean>())
        kept += handedOut
        val closing = synchronized(retired) { retired.filterNot { it in kept }.onEach(retired::remove) }
        closing.forEach { source ->
            try {
                (source as? AutoCloseable)?.close()
            } catch (e: Exception) {
                logcat(LogPriority.WARN, e) { "Failed to close source ${source.name} (${source.id})" }
            }
        }
    }
}
