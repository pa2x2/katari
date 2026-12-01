package app.katari.sync.server.update

import io.ktor.util.logging.KtorSimpleLogger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.days

/**
 * Asks for a newer server release when the server starts and once a day after, so whoever runs it hears of one before
 * a Katari update needs it. Admins see [available] on the web page; the log says it once per version.
 */
class UpdateCheck(private val runningVersion: String?) {
    private val log = KtorSimpleLogger("app.katari.sync.server.update")

    @Volatile
    var available: ServerRelease? = null
        private set

    /** Null for a server built from source, which no release is newer than. */
    fun start(scope: CoroutineScope): Job? {
        if (runningVersion == null) return null
        val releases = ServerReleases(runningVersion)
        return scope.launch(Dispatchers.IO) {
            var failing = false
            while (isActive) {
                runCatching { releases.newer() }
                    .onSuccess { newer ->
                        failing = false
                        if (newer != null && newer != available) {
                            log.info("Katari sync server ${newer.version} is available: ${newer.page}")
                        }
                        available = newer
                    }
                    // Said once until a check succeeds again, so a server kept offline doesn't repeat it every day.
                    .onFailure { e ->
                        if (!failing) log.warn("Couldn't check for a newer server version: ${e.message}")
                        failing = true
                    }
                delay(1.days)
            }
        }
    }
}
