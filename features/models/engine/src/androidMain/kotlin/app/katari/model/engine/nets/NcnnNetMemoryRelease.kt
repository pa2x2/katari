package app.katari.model.engine.nets

import android.content.ComponentCallbacks2
import android.content.res.Configuration
import kotlin.concurrent.thread

/**
 * Frees the loaded models once the app is in the background: their memory would otherwise make the system kill the
 * app sooner. Running a model again reloads it. Freeing nets takes hundreds of milliseconds, so it runs off the main
 * thread.
 */
internal class NcnnNetMemoryRelease(
    private val nets: NcnnNets,
) : ComponentCallbacks2 {
    override fun onTrimMemory(level: Int) {
        if (level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND) {
            val _ = thread(name = "ncnn-net-release") { nets.releaseAll() }
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) = Unit

    @Deprecated("Android delivers this as onTrimMemory(TRIM_MEMORY_COMPLETE), which releases the models")
    override fun onLowMemory() = Unit
}
