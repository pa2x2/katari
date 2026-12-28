package app.katari.appupdate.push.firebase

import app.katari.appupdate.push.ReleasePush
import com.google.firebase.installations.FirebaseInstallations
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.tasks.await
import tachiyomi.core.common.preference.Preference

/**
 * Follows the topic the release workflow sends each published release to (`.github/workflows/release-push.yml`), and
 * while the app is on Nightly the one for nightlies, so phones on Stable aren't sent a message for each.
 */
internal class FirebaseReleasePush(
    /** Whether Firebase may know this installation. True from before registering until it was forgotten. */
    private val registered: Preference<Boolean>,
    /** Whether Firebase may know this installation wants nightlies. True from before asking until it was taken back. */
    private val followsNightlies: Preference<Boolean>,
) : ReleasePush {
    private val messaging get() = FirebaseMessaging.getInstance()

    override suspend fun register(nightlies: Boolean) {
        registered.set(true)
        messaging.isAutoInitEnabled = true
        messaging.subscribeToTopic(RELEASES).await()
        if (nightlies) {
            followsNightlies.set(true)
            messaging.subscribeToTopic(NIGHTLIES).await()
        } else {
            leaveNightlies()
        }
    }

    override suspend fun unregister() {
        if (!registered.get()) return
        messaging.isAutoInitEnabled = false
        // First and awaited: Firebase keeps a subscription it couldn't make yet and would register again to make it
        messaging.unsubscribeFromTopic(RELEASES).await()
        leaveNightlies()
        messaging.unregister().await()
        FirebaseInstallations.getInstance().delete().await()
        registered.set(false)
    }

    private suspend fun leaveNightlies() {
        if (!followsNightlies.get()) return
        messaging.unsubscribeFromTopic(NIGHTLIES).await()
        followsNightlies.set(false)
    }

    private companion object {
        const val RELEASES = "android-releases"
        const val NIGHTLIES = "android-nightlies"
    }
}
