package app.katari.appupdate.push.firebase

import app.katari.appupdate.push.ReleasePush
import com.google.firebase.installations.FirebaseInstallations
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.tasks.await
import tachiyomi.core.common.preference.Preference

/** Follows the topic the release workflow sends each published release to (`.github/workflows/release-push.yml`). */
internal class FirebaseReleasePush(
    /** Whether Firebase may know this installation. True from before registering until it was forgotten. */
    private val registered: Preference<Boolean>,
) : ReleasePush {
    private val messaging get() = FirebaseMessaging.getInstance()

    override suspend fun register() {
        registered.set(true)
        messaging.isAutoInitEnabled = true
        messaging.subscribeToTopic(TOPIC).await()
    }

    override suspend fun unregister() {
        if (!registered.get()) return
        messaging.isAutoInitEnabled = false
        // First and awaited: Firebase keeps a subscription it couldn't make yet and would register again to make it
        messaging.unsubscribeFromTopic(TOPIC).await()
        messaging.unregister().await()
        FirebaseInstallations.getInstance().delete().await()
        registered.set(false)
    }

    private companion object {
        const val TOPIC = "android-releases"
    }
}
