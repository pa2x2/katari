package app.katari.model.engine.nets

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit

/**
 * Frees the loaded models once none has run for [IDLE_MINUTES]: the desktop tells apps nothing about memory pressure,
 * and the models would otherwise stay held until the app quits.
 */
@Inject
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
class NcnnNetIdleRelease : NcnnNetRelease {
    private val scheduler = Executors.newSingleThreadScheduledExecutor { task ->
        Thread(task, "ncnn-net-release").apply { isDaemon = true }
    }
    private var pending: ScheduledFuture<*>? = null
    private lateinit var release: () -> Unit

    override fun start(release: () -> Unit) {
        this.release = release
    }

    @Synchronized
    override fun onInUseChanged(inUse: Boolean) {
        pending?.cancel(false)
        pending = if (inUse) null else scheduler.schedule(release, IDLE_MINUTES, TimeUnit.MINUTES)
    }

    private companion object {
        const val IDLE_MINUTES = 2L
    }
}
