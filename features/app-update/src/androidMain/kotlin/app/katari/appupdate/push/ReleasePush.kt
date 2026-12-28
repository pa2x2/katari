package app.katari.appupdate.push

/**
 * The service that tells this installation of a release as it is published, the app closed or not. Only release builds
 * given a Firebase app contribute one; it hands what it hears to [ReleasePushReceiver].
 */
interface ReleasePush {
    /**
     * Has the service tell this installation of stable releases, and of nightlies only with [nightlies]. Safe to repeat,
     * which renews a registration that was lost.
     */
    suspend fun register(nightlies: Boolean)

    /** Has the service forget this installation; does nothing when it isn't registered. */
    suspend fun unregister()
}

interface ReleasePushReceiver {
    /** [version] was released, flagged on GitHub as a pre-release or not. */
    fun released(version: String, prerelease: Boolean)
}

/** What a [ReleasePush]'s Android service reads from the app's graph. */
interface ReleasePushGraph {
    val releasePushReceiver: ReleasePushReceiver
}
