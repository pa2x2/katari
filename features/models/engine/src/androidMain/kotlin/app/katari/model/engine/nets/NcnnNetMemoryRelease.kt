package app.katari.model.engine.nets

import android.app.Application
import android.content.ComponentCallbacks2
import android.content.res.Configuration
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import kotlin.concurrent.thread

/**
 * Frees the loaded models once the app is in the background: their memory would otherwise make the system kill the
 * app sooner.
 */
@Inject
@ContributesBinding(AppScope::class)
class NcnnNetMemoryRelease(private val application: Application) : NcnnNetRelease {
    override fun start(release: () -> Unit) = application.registerComponentCallbacks(MemoryCallbacks(release))
}

private class MemoryCallbacks(private val release: () -> Unit) : ComponentCallbacks2 {
    override fun onTrimMemory(level: Int) {
        if (level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND) {
            val _ = thread(name = "ncnn-net-release") { release() }
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) = Unit

    @Deprecated("Android delivers this as onTrimMemory(TRIM_MEMORY_COMPLETE), which releases the models")
    override fun onLowMemory() = Unit
}
