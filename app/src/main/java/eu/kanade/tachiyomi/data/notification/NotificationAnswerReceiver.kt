package eu.kanade.tachiyomi.data.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import app.katari.android.di.appGraph

/** Answers a notification's action that runs something in the background, for [AndroidNotificationPoster]. */
class NotificationAnswerReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == AndroidNotificationPoster.ACTION_ANSWER) context.appGraph.notificationPoster.answer(intent)
    }
}
