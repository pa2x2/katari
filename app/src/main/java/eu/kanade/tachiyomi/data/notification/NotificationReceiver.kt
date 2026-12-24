package eu.kanade.tachiyomi.data.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import app.katari.android.di.appGraph
import app.katari.ui.notification.NotificationCommand
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.EmptyCoroutineContext
import eu.kanade.tachiyomi.BuildConfig.APPLICATION_ID as ID

/**
 * Answers notifications where that has to outlive the app's process: it carries out the [NotificationCommand]s the
 * poster sends it.
 */
class NotificationReceiver : BroadcastReceiver() {

    private lateinit var graph: NotificationReceiverGraph

    private val scope by lazy { graph.appScope }

    override fun onReceive(context: Context, intent: Intent) {
        graph = context.appGraph
        when (intent.action) {
            ACTION_MARK_CONSUMED ->
                answer(intent, intent.childIdsPayload()?.toCommand(NotificationCommand::MarkConsumed))
            ACTION_DOWNLOAD_CHILDREN ->
                answer(intent, intent.childIdsPayload()?.toCommand(NotificationCommand::Download))
            ACTION_PAUSE_DOWNLOADS -> answer(intent, NotificationCommand.PauseDownloads)
            ACTION_RESUME_DOWNLOADS -> answer(intent, NotificationCommand.ResumeDownloads)
            ACTION_RETRY_DOWNLOADS -> answer(intent, NotificationCommand.RetryDownloads)
            ACTION_CANCEL_DOWNLOADS -> answer(intent, NotificationCommand.CancelDownloads)
            ACTION_PAUSE_CHAPTER_WORK ->
                answer(intent, intent.getStringExtra(EXTRA_KIND)?.let(NotificationCommand::PauseChapterWork))
            ACTION_RESUME_CHAPTER_WORK ->
                answer(intent, intent.getStringExtra(EXTRA_KIND)?.let(NotificationCommand::ResumeChapterWork))
            ACTION_CANCEL_CHAPTER_WORK ->
                answer(intent, intent.getStringExtra(EXTRA_KIND)?.let(NotificationCommand::CancelChapterWork))
            ACTION_RETRY_CHAPTER_WORK ->
                answer(intent, intent.getStringExtra(EXTRA_KIND)?.let(NotificationCommand::RetryChapterWork))
        }
    }

    private fun answer(intent: Intent, command: NotificationCommand?) {
        graph.notificationPoster.withdrawAnswered(intent)
        carryOut(command)
    }

    private fun carryOut(command: NotificationCommand?) {
        command ?: return
        async(scope, Dispatchers.IO) {
            graph.notificationCommandRunner.carryOut(command)
        }
    }

    private fun BroadcastReceiver.async(
        scope: CoroutineScope,
        context: CoroutineContext = EmptyCoroutineContext,
        start: CoroutineStart = CoroutineStart.DEFAULT,
        block: suspend CoroutineScope.() -> Unit,
    ) {
        val result = goAsync()
        scope.launch(context, start) {
            try {
                block()
            } finally {
                result.finish()
            }
        }
    }

    private data class ChildIdsPayload(
        val profileId: Long,
        val entryId: Long,
        val childIds: LongArray,
    ) {
        fun toCommand(command: (profileId: Long, entryId: Long, childIds: List<Long>) -> NotificationCommand) =
            command(profileId, entryId, childIds.toList())
    }

    private fun Intent.childIdsPayload(): ChildIdsPayload? {
        val profileId = getLongExtra(EXTRA_PROFILE_ID, -1L)
        val entryId = getLongExtra(EXTRA_ENTRY_ID, -1)
        val childIds = getLongArrayExtra(EXTRA_CHILD_IDS) ?: return null
        return ChildIdsPayload(profileId, entryId, childIds).takeIf { it.isValid() }
    }

    private fun ChildIdsPayload.isValid(): Boolean {
        return profileId > -1 && entryId > -1 && childIds.isNotEmpty()
    }

    companion object {
        private const val NAME = "NotificationReceiver"

        private const val ACTION_MARK_CONSUMED = "$ID.$NAME.MARK_CONSUMED"
        private const val ACTION_DOWNLOAD_CHILDREN = "$ID.$NAME.ACTION_DOWNLOAD_CHILDREN"
        private const val ACTION_PAUSE_DOWNLOADS = "$ID.$NAME.PAUSE_DOWNLOADS"
        private const val ACTION_RESUME_DOWNLOADS = "$ID.$NAME.RESUME_DOWNLOADS"
        private const val ACTION_RETRY_DOWNLOADS = "$ID.$NAME.RETRY_DOWNLOADS"
        private const val ACTION_CANCEL_DOWNLOADS = "$ID.$NAME.CANCEL_DOWNLOADS"
        private const val ACTION_PAUSE_CHAPTER_WORK = "$ID.$NAME.PAUSE_CHAPTER_WORK"
        private const val ACTION_RESUME_CHAPTER_WORK = "$ID.$NAME.RESUME_CHAPTER_WORK"
        private const val ACTION_CANCEL_CHAPTER_WORK = "$ID.$NAME.CANCEL_CHAPTER_WORK"
        private const val ACTION_RETRY_CHAPTER_WORK = "$ID.$NAME.RETRY_CHAPTER_WORK"

        private const val EXTRA_ENTRY_ID = "$ID.$NAME.EXTRA_ENTRY_ID"
        private const val EXTRA_CHILD_IDS = "$ID.$NAME.EXTRA_CHILD_IDS"
        private const val EXTRA_PROFILE_ID = "$ID.$NAME.EXTRA_PROFILE_ID"
        private const val EXTRA_KIND = "$ID.$NAME.EXTRA_KIND"

        /** What has the receiver carry out [command], as a notification's answer. */
        internal fun commandIntent(context: Context, command: NotificationCommand): Intent {
            val intent = Intent(context, NotificationReceiver::class.java)
            return when (command) {
                is NotificationCommand.MarkConsumed ->
                    intent.childrenCommand(ACTION_MARK_CONSUMED, command.profileId, command.entryId, command.childIds)
                is NotificationCommand.Download ->
                    intent.childrenCommand(
                        ACTION_DOWNLOAD_CHILDREN,
                        command.profileId,
                        command.entryId,
                        command.childIds,
                    )
                NotificationCommand.PauseDownloads -> intent.setAction(ACTION_PAUSE_DOWNLOADS)
                NotificationCommand.ResumeDownloads -> intent.setAction(ACTION_RESUME_DOWNLOADS)
                NotificationCommand.RetryDownloads -> intent.setAction(ACTION_RETRY_DOWNLOADS)
                NotificationCommand.CancelDownloads -> intent.setAction(ACTION_CANCEL_DOWNLOADS)
                is NotificationCommand.PauseChapterWork ->
                    intent.setAction(ACTION_PAUSE_CHAPTER_WORK).putExtra(EXTRA_KIND, command.kind)
                is NotificationCommand.ResumeChapterWork ->
                    intent.setAction(ACTION_RESUME_CHAPTER_WORK).putExtra(EXTRA_KIND, command.kind)
                is NotificationCommand.CancelChapterWork ->
                    intent.setAction(ACTION_CANCEL_CHAPTER_WORK).putExtra(EXTRA_KIND, command.kind)
                is NotificationCommand.RetryChapterWork ->
                    intent.setAction(ACTION_RETRY_CHAPTER_WORK).putExtra(EXTRA_KIND, command.kind)
            }
        }

        private fun Intent.childrenCommand(action: String, profileId: Long, entryId: Long, childIds: List<Long>) =
            setAction(action)
                .putExtra(EXTRA_PROFILE_ID, profileId)
                .putExtra(EXTRA_ENTRY_ID, entryId)
                .putExtra(EXTRA_CHILD_IDS, childIds.toLongArray())
    }
}
