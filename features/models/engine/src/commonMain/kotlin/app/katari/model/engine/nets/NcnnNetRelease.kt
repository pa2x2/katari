package app.katari.model.engine.nets

import app.katari.core.common.platform.PlatformFacility

/**
 * When the platform has the loaded models freed, which take hundreds of megabytes. Running a model again reloads it.
 */
@PlatformFacility
interface NcnnNetRelease {
    /**
     * Has [release] called, from now on, each time the models should be freed. It takes hundreds of milliseconds, so it
     * is called on a thread that may wait.
     */
    fun start(release: () -> Unit)

    /** Hears when the first model is taken into use and when the last one is given back, under the nets' lock. */
    fun onInUseChanged(inUse: Boolean) = Unit
}
