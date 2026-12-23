package app.katari.appupdate.push.firebase

import app.katari.appupdate.push.ReleasePushGraph
import app.katari.core.metro.metroGraph
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

class ReleaseMessagingService : FirebaseMessagingService() {
    override fun onMessageReceived(message: RemoteMessage) {
        val version = message.data["version"] ?: return
        metroGraph<ReleasePushGraph>().releasePushReceiver
            .released(version, prerelease = message.data["prerelease"].toBoolean())
    }
}
