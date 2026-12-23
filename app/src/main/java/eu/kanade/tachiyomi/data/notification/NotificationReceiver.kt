package eu.kanade.tachiyomi.data.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import app.katari.android.di.appGraph
import app.katari.entry.interactions.navigation.EntryOpenOptions
import app.katari.ui.notification.NotificationCommand
import eu.kanade.tachiyomi.ui.main.MainActivity
import eu.kanade.tachiyomi.ui.main.destination.HomeDestination
import eu.kanade.tachiyomi.util.system.toast
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import tachiyomi.core.common.Constants
import tachiyomi.i18n.*
import tachiyomi.i18n.context.stringResource
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.EmptyCoroutineContext
import eu.kanade.tachiyomi.BuildConfig.APPLICATION_ID as ID

/**
 * Answers notifications where that has to outlive the app's process: it carries out the [NotificationCommand]s the
 * poster sends it, and opens a chapter once the main activity has switched to the chapter's profile.
 */
class NotificationReceiver : BroadcastReceiver() {

    private lateinit var graph: NotificationReceiverGraph

    private val scope by lazy { graph.appScope }

    override fun onReceive(context: Context, intent: Intent) {
        graph = context.appGraph
        when (intent.action) {
            ACTION_OPEN_CHILD -> openChild(context, intent.openChildPayload())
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
        }
    }

    private fun openChild(context: Context, payload: OpenChildPayload?) {
        payload ?: return
        async(scope, Dispatchers.IO) {
            val destination = HomeDestination.Chapter(
                profileId = payload.profileId,
                entryId = payload.visibleEntryId,
                ownerEntryId = payload.ownerEntryId,
                chapterId = payload.childId,
            )
            val opened = graph.homeChapterOpener.open(
                context,
                destination,
                EntryOpenOptions(newTask = true, clearTop = true),
            )
            if (!opened) {
                withContext(Dispatchers.Main) {
                    context.toast(context.stringResource(MR.strings.error))
                }
            }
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

    private data class OpenChildPayload(
        val profileId: Long,
        val visibleEntryId: Long,
        val ownerEntryId: Long,
        val childId: Long,
    )

    private data class ChildIdsPayload(
        val profileId: Long,
        val entryId: Long,
        val childIds: LongArray,
    ) {
        fun toCommand(command: (profileId: Long, entryId: Long, childIds: List<Long>) -> NotificationCommand) =
            command(profileId, entryId, childIds.toList())
    }

    private fun Intent.openChildPayload(): OpenChildPayload? {
        val profileId = getLongExtra(EXTRA_PROFILE_ID, -1)
        val visibleEntryId = getLongExtra(EXTRA_VISIBLE_ENTRY_ID, -1)
        val ownerEntryId = getLongExtra(EXTRA_OWNER_ENTRY_ID, visibleEntryId)
        val childId = getLongExtra(EXTRA_CHILD_ID, -1)
        return OpenChildPayload(profileId, visibleEntryId, ownerEntryId, childId).takeIf { it.isValid() }
    }

    private fun Intent.childIdsPayload(): ChildIdsPayload? {
        val profileId = getLongExtra(EXTRA_PROFILE_ID, -1L)
        val entryId = getLongExtra(EXTRA_ENTRY_ID, -1)
        val childIds = getLongArrayExtra(EXTRA_CHILD_IDS) ?: return null
        return ChildIdsPayload(profileId, entryId, childIds).takeIf { it.isValid() }
    }

    private fun OpenChildPayload.isValid(): Boolean {
        return profileId > -1 && visibleEntryId > -1 && ownerEntryId > -1 && childId > -1
    }

    private fun ChildIdsPayload.isValid(): Boolean {
        return profileId > -1 && entryId > -1 && childIds.isNotEmpty()
    }

    companion object {
        private const val NAME = "NotificationReceiver"

        private const val ACTION_OPEN_CHILD = "$ID.$NAME.ACTION_OPEN_CHILD"
        private const val ACTION_ROUTE_PROFILE_NOTIFICATION = "$ID.$NAME.ACTION_ROUTE_PROFILE_NOTIFICATION"
        private const val ACTION_MARK_CONSUMED = "$ID.$NAME.MARK_CONSUMED"
        private const val ACTION_DOWNLOAD_CHILDREN = "$ID.$NAME.ACTION_DOWNLOAD_CHILDREN"
        private const val ACTION_PAUSE_DOWNLOADS = "$ID.$NAME.PAUSE_DOWNLOADS"
        private const val ACTION_RESUME_DOWNLOADS = "$ID.$NAME.RESUME_DOWNLOADS"
        private const val ACTION_RETRY_DOWNLOADS = "$ID.$NAME.RETRY_DOWNLOADS"
        private const val ACTION_CANCEL_DOWNLOADS = "$ID.$NAME.CANCEL_DOWNLOADS"
        private const val ACTION_PAUSE_CHAPTER_WORK = "$ID.$NAME.PAUSE_CHAPTER_WORK"
        private const val ACTION_RESUME_CHAPTER_WORK = "$ID.$NAME.RESUME_CHAPTER_WORK"
        private const val ACTION_CANCEL_CHAPTER_WORK = "$ID.$NAME.CANCEL_CHAPTER_WORK"

        private const val EXTRA_VISIBLE_ENTRY_ID = "$ID.$NAME.EXTRA_VISIBLE_ENTRY_ID"
        private const val EXTRA_OWNER_ENTRY_ID = "$ID.$NAME.EXTRA_OWNER_ENTRY_ID"
        private const val EXTRA_ENTRY_ID = "$ID.$NAME.EXTRA_ENTRY_ID"
        private const val EXTRA_CHILD_ID = "$ID.$NAME.EXTRA_CHILD_ID"
        private const val EXTRA_CHILD_IDS = "$ID.$NAME.EXTRA_CHILD_IDS"
        private const val EXTRA_PROFILE_ID = "$ID.$NAME.EXTRA_PROFILE_ID"
        private const val EXTRA_KIND = "$ID.$NAME.EXTRA_KIND"
        private const val EXTRA_ROUTED_ACTION = "$ID.$NAME.EXTRA_ROUTED_ACTION"

        /** The entry whose chapter or episode [intent] opens through the app; null for any other intent. */
        internal fun routedChildEntryId(intent: Intent): Long? = intent
            .takeIf {
                it.action == ACTION_ROUTE_PROFILE_NOTIFICATION &&
                    it.getStringExtra(EXTRA_ROUTED_ACTION) == ACTION_OPEN_CHILD
            }
            ?.getLongExtra(EXTRA_VISIBLE_ENTRY_ID, -1L)
            ?.takeIf { it > -1L }

        internal fun isProfileNotificationIntent(intent: Intent): Boolean =
            intent.action == ACTION_ROUTE_PROFILE_NOTIFICATION && intent.hasExtra(EXTRA_ROUTED_ACTION)

        internal fun dispatchProfileNotificationIntent(context: Context, intent: Intent) {
            val receiverAction = intent.getStringExtra(EXTRA_ROUTED_ACTION) ?: return
            val broadcast = Intent(context, NotificationReceiver::class.java).apply {
                action = receiverAction
                putExtras(intent)
                putExtra(EXTRA_PROFILE_ID, intent.getLongExtra(Constants.PROFILE_EXTRA, -1L))
            }
            context.sendBroadcast(broadcast)
        }

        /** What has the main activity open a chapter in its profile, as [HomeDestination.Chapter] asks. */
        internal fun profileChildIntent(
            context: Context,
            profileId: Long,
            visibleEntryId: Long,
            ownerEntryId: Long,
            childId: Long,
        ): Intent {
            return profileNotificationIntent(context, profileId, ACTION_OPEN_CHILD).apply {
                putExtra(EXTRA_VISIBLE_ENTRY_ID, visibleEntryId)
                putExtra(EXTRA_OWNER_ENTRY_ID, ownerEntryId)
                putExtra(EXTRA_CHILD_ID, childId)
            }
        }

        private fun profileNotificationIntent(
            context: Context,
            profileId: Long,
            receiverAction: String,
        ): Intent {
            return Intent(context, MainActivity::class.java).apply {
                action = ACTION_ROUTE_PROFILE_NOTIFICATION
                data = Uri.Builder()
                    .scheme("katari")
                    .authority("notification-action")
                    .appendPath(receiverAction)
                    .appendPath(profileId.toString())
                    .build()
                addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
                putExtra(Constants.PROFILE_EXTRA, profileId)
                putExtra(EXTRA_ROUTED_ACTION, receiverAction)
            }
        }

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
            }
        }

        private fun Intent.childrenCommand(action: String, profileId: Long, entryId: Long, childIds: List<Long>) =
            setAction(action)
                .putExtra(EXTRA_PROFILE_ID, profileId)
                .putExtra(EXTRA_ENTRY_ID, entryId)
                .putExtra(EXTRA_CHILD_IDS, childIds.toLongArray())
    }
}
