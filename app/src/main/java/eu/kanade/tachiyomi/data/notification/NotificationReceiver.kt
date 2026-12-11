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
 * poster sends it, opens a chapter once the main activity has switched to the chapter's profile, and still answers the
 * actions that earlier versions' notifications carry.
 */
class NotificationReceiver : BroadcastReceiver() {

    private lateinit var graph: NotificationReceiverGraph

    private val entryMergeNavigationFeature by lazy { graph.entryMergeNavigationFeature }
    private val scope by lazy { graph.appScope }

    override fun onReceive(context: Context, intent: Intent) {
        graph = context.appGraph
        when (intent.action) {
            ACTION_OPEN_EPISODE -> {
                openLegacyChild(context, intent.legacyEpisodeOpenChildPayload())
            }
            ACTION_OPEN_CHILD -> {
                val payload = intent.openChildPayload()
                if (payload != null) {
                    openChild(context, payload)
                } else {
                    openLegacyChild(context, intent.legacyGenericOpenChildPayload())
                }
            }
            ACTION_OPEN_CHAPTER -> {
                openLegacyChild(context, intent.legacyChapterOpenChildPayload())
            }
            ACTION_MARK_AS_READ -> {
                handleLegacyProfileAction(context, intent) {
                    graph.notificationPoster.withdrawAnswered(intent)
                    carryOut(intent.legacyChapterUrlsPayload(), NotificationCommand::MarkConsumed)
                }
            }
            ACTION_DOWNLOAD_CHAPTER -> {
                handleLegacyProfileAction(context, intent) {
                    graph.notificationPoster.withdrawAnswered(intent)
                    carryOut(intent.legacyChapterUrlsPayload(), NotificationCommand::Download)
                }
            }
            ACTION_MARK_CONSUMED -> {
                handleLegacyProfileAction(context, intent) {
                    graph.notificationPoster.withdrawAnswered(intent)
                    carryOut(intent.childIdsPayload()?.toCommand(NotificationCommand::MarkConsumed))
                }
            }
            ACTION_DOWNLOAD_CHILDREN -> {
                handleLegacyProfileAction(context, intent) {
                    graph.notificationPoster.withdrawAnswered(intent)
                    carryOut(intent.childIdsPayload()?.toCommand(NotificationCommand::Download))
                }
            }
            ACTION_PAUSE_DOWNLOADS -> answer(intent, NotificationCommand.PauseDownloads)
            ACTION_RESUME_DOWNLOADS -> answer(intent, NotificationCommand.ResumeDownloads)
            ACTION_CANCEL_DOWNLOADS -> answer(intent, NotificationCommand.CancelDownloads)
            ACTION_PAUSE_TRANSLATIONS -> answer(intent, NotificationCommand.PauseTranslations)
            ACTION_RESUME_TRANSLATIONS -> answer(intent, NotificationCommand.ResumeTranslations)
            ACTION_CANCEL_TRANSLATIONS -> answer(intent, NotificationCommand.CancelTranslations)
            ACTION_MARK_AS_WATCHED -> {
                handleLegacyProfileAction(context, intent) {
                    graph.notificationPoster.withdrawAnswered(intent)
                    carryOut(intent.legacyEpisodeIdsPayload()?.toCommand(NotificationCommand::MarkConsumed))
                }
            }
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
                    context.toast(context.stringResource(MR.strings.chapter_error))
                }
            }
        }
    }

    private fun openLegacyChild(context: Context, payload: LegacyOpenChildPayload?) {
        payload ?: return
        async(scope, Dispatchers.IO) {
            val destination = entryMergeNavigationFeature.resolveLegacyNotification(payload.ownerEntryId)
                ?: return@async
            context.startActivity(
                profileChildIntent(
                    context = context,
                    profileId = destination.requestedSubject.profileId,
                    visibleEntryId = payload.visibleEntryId ?: destination.visibleEntryId,
                    ownerEntryId = payload.ownerEntryId,
                    childId = payload.childId,
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }
    }

    private fun answer(intent: Intent, command: NotificationCommand) {
        graph.notificationPoster.withdrawAnswered(intent)
        carryOut(command)
    }

    private fun carryOut(command: NotificationCommand?) {
        command ?: return
        async(scope, Dispatchers.IO) {
            graph.notificationCommandRunner.carryOut(command)
        }
    }

    private fun carryOut(
        payload: ChildUrlsPayload?,
        command: (profileId: Long, entryId: Long, childIds: List<Long>) -> NotificationCommand,
    ) {
        payload ?: return
        async(scope, Dispatchers.IO) {
            val urls = payload.childUrls.toSet()
            val childIds = graph.entryChapterRepository.getChaptersByEntryIdAwait(payload.entryId)
                .filter { it.url in urls }
                .map { it.id }
            graph.notificationCommandRunner.carryOut(command(payload.profileId, payload.entryId, childIds))
        }
    }

    private fun handleLegacyProfileAction(context: Context, intent: Intent, routedAction: () -> Unit) {
        if (intent.hasExtra(EXTRA_PROFILE_ID)) {
            routedAction()
            return
        }
        val entryId = when (intent.action) {
            ACTION_MARK_AS_WATCHED -> intent.getLongExtra(EXTRA_ANIME_ID, -1L)
            ACTION_MARK_AS_READ, ACTION_DOWNLOAD_CHAPTER -> intent.getLongExtra(EXTRA_MANGA_ID, -1L)
            ACTION_MARK_CONSUMED, ACTION_DOWNLOAD_CHILDREN -> intent.getLongExtra(EXTRA_ENTRY_ID, -1L)
            else -> -1L
        }
        if (entryId <= -1L) return
        async(scope, Dispatchers.IO) {
            val destination = entryMergeNavigationFeature.resolveLegacyNotification(entryId) ?: return@async
            context.startActivity(
                profileNotificationIntent(
                    context = context,
                    profileId = destination.requestedSubject.profileId,
                    receiverAction = checkNotNull(intent.action),
                ).putExtras(intent).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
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

    private data class LegacyOpenChildPayload(
        val visibleEntryId: Long? = null,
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

    private data class ChildUrlsPayload(
        val profileId: Long,
        val entryId: Long,
        val childUrls: Array<String>,
    )

    private fun Intent.openChildPayload(): OpenChildPayload? {
        val profileId = getLongExtra(EXTRA_PROFILE_ID, -1)
        val visibleEntryId = getLongExtra(EXTRA_VISIBLE_ENTRY_ID, -1)
        val ownerEntryId = getLongExtra(EXTRA_OWNER_ENTRY_ID, visibleEntryId)
        val childId = getLongExtra(EXTRA_CHILD_ID, -1)
        return OpenChildPayload(profileId, visibleEntryId, ownerEntryId, childId).takeIf { it.isValid() }
    }

    private fun Intent.legacyEpisodeOpenChildPayload(): LegacyOpenChildPayload? {
        val visibleEntryId = getLongExtra(EXTRA_ANIME_ID, -1)
        val ownerEntryId = getLongExtra(EXTRA_OWNER_ANIME_ID, visibleEntryId)
        val childId = getLongExtra(EXTRA_EPISODE_ID, -1)
        return LegacyOpenChildPayload(visibleEntryId, ownerEntryId, childId).takeIf { it.isValid() }
    }

    private fun Intent.legacyChapterOpenChildPayload(): LegacyOpenChildPayload? {
        val ownerEntryId = getLongExtra(EXTRA_MANGA_ID, -1)
        val childId = getLongExtra(EXTRA_CHAPTER_ID, -1)
        return LegacyOpenChildPayload(ownerEntryId = ownerEntryId, childId = childId).takeIf { it.isValid() }
    }

    private fun Intent.legacyGenericOpenChildPayload(): LegacyOpenChildPayload? {
        val visibleEntryId = getLongExtra(EXTRA_VISIBLE_ENTRY_ID, -1L)
        val ownerEntryId = getLongExtra(EXTRA_OWNER_ENTRY_ID, visibleEntryId)
        val childId = getLongExtra(EXTRA_CHILD_ID, -1L)
        return LegacyOpenChildPayload(visibleEntryId, ownerEntryId, childId).takeIf { it.isValid() }
    }

    private fun Intent.childIdsPayload(): ChildIdsPayload? {
        val profileId = getLongExtra(EXTRA_PROFILE_ID, -1L)
        val entryId = getLongExtra(EXTRA_ENTRY_ID, -1)
        val childIds = getLongArrayExtra(EXTRA_CHILD_IDS) ?: return null
        return ChildIdsPayload(profileId, entryId, childIds).takeIf { it.isValid() }
    }

    private fun Intent.legacyEpisodeIdsPayload(): ChildIdsPayload? {
        val profileId = getLongExtra(EXTRA_PROFILE_ID, -1L)
        val entryId = getLongExtra(EXTRA_ANIME_ID, -1)
        val childIds = getLongArrayExtra(EXTRA_EPISODE_IDS) ?: return null
        return ChildIdsPayload(profileId, entryId, childIds).takeIf { it.isValid() }
    }

    private fun Intent.legacyChapterUrlsPayload(): ChildUrlsPayload? {
        val profileId = getLongExtra(EXTRA_PROFILE_ID, -1L)
        val entryId = getLongExtra(EXTRA_MANGA_ID, -1)
        val childUrls = getStringArrayExtra(EXTRA_CHAPTER_URL) ?: return null
        return ChildUrlsPayload(profileId, entryId, childUrls).takeIf { it.isValid() }
    }

    private fun OpenChildPayload.isValid(): Boolean {
        return profileId > -1 && visibleEntryId > -1 && ownerEntryId > -1 && childId > -1
    }

    private fun LegacyOpenChildPayload.isValid(): Boolean {
        return ownerEntryId > -1 && childId > -1
    }

    private fun ChildIdsPayload.isValid(): Boolean {
        return profileId > -1 && entryId > -1 && childIds.isNotEmpty()
    }

    private fun ChildUrlsPayload.isValid(): Boolean {
        return profileId > -1 && entryId > -1 && childUrls.isNotEmpty()
    }

    companion object {
        private const val NAME = "NotificationReceiver"

        private const val ACTION_OPEN_EPISODE = "$ID.$NAME.ACTION_OPEN_EPISODE"
        private const val ACTION_OPEN_CHILD = "$ID.$NAME.ACTION_OPEN_CHILD"
        private const val ACTION_ROUTE_PROFILE_NOTIFICATION = "$ID.$NAME.ACTION_ROUTE_PROFILE_NOTIFICATION"
        private const val ACTION_MARK_AS_READ = "$ID.$NAME.MARK_AS_READ"
        private const val ACTION_MARK_AS_WATCHED = "$ID.$NAME.MARK_AS_WATCHED"
        private const val ACTION_MARK_CONSUMED = "$ID.$NAME.MARK_CONSUMED"
        private const val ACTION_OPEN_CHAPTER = "$ID.$NAME.ACTION_OPEN_CHAPTER"
        private const val ACTION_DOWNLOAD_CHAPTER = "$ID.$NAME.ACTION_DOWNLOAD_CHAPTER"
        private const val ACTION_DOWNLOAD_CHILDREN = "$ID.$NAME.ACTION_DOWNLOAD_CHILDREN"
        private const val ACTION_PAUSE_DOWNLOADS = "$ID.$NAME.PAUSE_DOWNLOADS"
        private const val ACTION_RESUME_DOWNLOADS = "$ID.$NAME.RESUME_DOWNLOADS"
        private const val ACTION_CANCEL_DOWNLOADS = "$ID.$NAME.CANCEL_DOWNLOADS"
        private const val ACTION_PAUSE_TRANSLATIONS = "$ID.$NAME.PAUSE_TRANSLATIONS"
        private const val ACTION_RESUME_TRANSLATIONS = "$ID.$NAME.RESUME_TRANSLATIONS"
        private const val ACTION_CANCEL_TRANSLATIONS = "$ID.$NAME.CANCEL_TRANSLATIONS"

        private const val EXTRA_ANIME_ID = "$ID.$NAME.EXTRA_ANIME_ID"
        private const val EXTRA_OWNER_ANIME_ID = "$ID.$NAME.EXTRA_OWNER_ANIME_ID"
        private const val EXTRA_EPISODE_ID = "$ID.$NAME.EXTRA_EPISODE_ID"
        private const val EXTRA_EPISODE_IDS = "$ID.$NAME.EXTRA_EPISODE_IDS"
        private const val EXTRA_MANGA_ID = "$ID.$NAME.EXTRA_MANGA_ID"
        private const val EXTRA_CHAPTER_ID = "$ID.$NAME.EXTRA_CHAPTER_ID"
        private const val EXTRA_CHAPTER_URL = "$ID.$NAME.EXTRA_CHAPTER_URL"
        private const val EXTRA_VISIBLE_ENTRY_ID = "$ID.$NAME.EXTRA_VISIBLE_ENTRY_ID"
        private const val EXTRA_OWNER_ENTRY_ID = "$ID.$NAME.EXTRA_OWNER_ENTRY_ID"
        private const val EXTRA_ENTRY_ID = "$ID.$NAME.EXTRA_ENTRY_ID"
        private const val EXTRA_CHILD_ID = "$ID.$NAME.EXTRA_CHILD_ID"
        private const val EXTRA_CHILD_IDS = "$ID.$NAME.EXTRA_CHILD_IDS"
        private const val EXTRA_PROFILE_ID = "$ID.$NAME.EXTRA_PROFILE_ID"
        private const val EXTRA_ROUTED_ACTION = "$ID.$NAME.EXTRA_ROUTED_ACTION"

        /** The entry whose chapter or episode [intent] opens through the app; null for any other intent. */
        internal fun routedChildEntryId(intent: Intent): Long? = intent
            .takeIf {
                it.action == ACTION_ROUTE_PROFILE_NOTIFICATION &&
                    it.getStringExtra(EXTRA_ROUTED_ACTION) == ACTION_OPEN_CHILD
            }
            ?.getLongExtra(EXTRA_VISIBLE_ENTRY_ID, -1L)
            ?.takeIf { it > -1L }

        internal fun dispatchProfileNotificationIntent(context: Context, intent: Intent): Boolean {
            if (intent.action != ACTION_ROUTE_PROFILE_NOTIFICATION) return false
            val receiverAction = intent.getStringExtra(EXTRA_ROUTED_ACTION) ?: return false
            val broadcast = Intent(context, NotificationReceiver::class.java).apply {
                action = receiverAction
                putExtras(intent)
                putExtra(EXTRA_PROFILE_ID, intent.getLongExtra(Constants.PROFILE_EXTRA, -1L))
            }
            context.sendBroadcast(broadcast)
            return true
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
                NotificationCommand.CancelDownloads -> intent.setAction(ACTION_CANCEL_DOWNLOADS)
                NotificationCommand.PauseTranslations -> intent.setAction(ACTION_PAUSE_TRANSLATIONS)
                NotificationCommand.ResumeTranslations -> intent.setAction(ACTION_RESUME_TRANSLATIONS)
                NotificationCommand.CancelTranslations -> intent.setAction(ACTION_CANCEL_TRANSLATIONS)
            }
        }

        private fun Intent.childrenCommand(action: String, profileId: Long, entryId: Long, childIds: List<Long>) =
            setAction(action)
                .putExtra(EXTRA_PROFILE_ID, profileId)
                .putExtra(EXTRA_ENTRY_ID, entryId)
                .putExtra(EXTRA_CHILD_IDS, childIds.toLongArray())
    }
}
