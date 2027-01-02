package eu.kanade.tachiyomi.data.library.notification

import app.katari.core.platform.PlatformContext
import app.katari.entry.interactions.library.EntryLibraryUpdateNotificationAction
import app.katari.entry.interactions.library.EntryLibraryUpdateNotificationDestination
import app.katari.entry.interactions.library.EntryLibraryUpdateNotificationFeature
import app.katari.entry.interactions.library.EntryLibraryUpdateNotificationGroup
import app.katari.entry.interactions.library.EntryLibraryUpdateNotificationInput
import app.katari.entry.interactions.library.EntryLibraryUpdateNotificationItem
import app.katari.entry.interactions.library.EntryLibraryUpdateNotificationText
import app.katari.entry.interactions.library.EntryLibraryUpdateQueueWarning
import app.katari.notification.AppNotificationKind
import app.katari.notification.LibraryUpdatesNotificationKind
import app.katari.platform.presentation.platformPresentation
import app.katari.ui.link.WebsiteLinks
import app.katari.ui.notification.AppNotification
import app.katari.ui.notification.NotificationAction
import app.katari.ui.notification.NotificationCommand
import app.katari.ui.notification.NotificationKey
import app.katari.ui.notification.NotificationPoster
import app.katari.ui.notification.NotificationProgress
import app.katari.ui.notification.NotificationResponse
import app.katari.ui.notification.NotificationUrgency
import coil3.Image
import coil3.ImageLoader
import coil3.request.ImageRequest
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.data.coil.ImageLoaderPlatform
import eu.kanade.tachiyomi.data.library.label
import eu.kanade.tachiyomi.ui.main.destination.HomeDestination
import eu.kanade.tachiyomi.util.lang.chop
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.library.model.LibraryItem
import tachiyomi.domain.library.service.LibraryUpdateQueue
import tachiyomi.domain.library.service.MetadataUpdateRunner
import tachiyomi.domain.library.update.model.LibraryUpdateProgress
import tachiyomi.i18n.*
import tachiyomi.i18n.locale.formatLocale
import tachiyomi.i18n.platform.pluralStringResource
import tachiyomi.i18n.platform.stringResource
import tachiyomi.i18n.text.joinToLine
import java.math.RoundingMode
import java.text.NumberFormat
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

/**
 * The notifications of one library update or metadata refresh: the progress, replaced in place and taken away when the
 * update ends, the warning about checking much of one source, the failures, and what the update found. That is a group
 * of a summary, which opens the profile's Updates, and a notification for each entry with its own actions; a profile
 * that hides notification content gets only the summary, without titles. The profile's name shows while there is more
 * than one profile.
 *
 * Unscoped: each update gets its own, which keeps that update's progress.
 */
@Inject
@ContributesBinding(AppScope::class)
class LibraryUpdateNotifier(
    private val context: PlatformContext,
    private val notifications: NotificationPoster,
    private val notificationFeature: EntryLibraryUpdateNotificationFeature,
    private val notificationProfiles: LibraryUpdateNotificationProfiles,
    private val imageLoader: ImageLoader,
    private val imageLoaderPlatform: ImageLoaderPlatform,
    private val websiteLinks: WebsiteLinks,
    // The queue and the runner build the updates this serves
    private val queue: Lazy<LibraryUpdateQueue>,
    private val metadataUpdateRunner: Lazy<MetadataUpdateRunner>,
) : LibraryUpdateNotifications {
    private val percentFormatter = NumberFormat.getPercentInstance(formatLocale()).apply {
        roundingMode = RoundingMode.DOWN
        maximumFractionDigits = 0
    }

    private var notificationProfile: LibraryUpdateNotificationProfile? = null
    private var lastProgressShown: TimeSource.Monotonic.ValueTimeMark? = null

    /** What the progress last showed, to show it again when the queue behind it changes. */
    private var lastProgress: LibraryUpdateProgress? = null

    /** Name of the profile whose update runs after this one; null while none waits. */
    private var nextInQueue: String? = null

    private suspend fun profile(profileId: Long): LibraryUpdateNotificationProfile {
        return notificationProfile?.takeIf { it.id == profileId }
            ?: notificationProfiles.resolve(profileId).also { notificationProfile = it }
    }

    /** What a library update of [profileId] shows before its first progress, such as while it starts. */
    suspend fun startingProgress(profileId: Long): AppNotification {
        val profile = profile(profileId)
        return progressNotification(
            profile,
            title = context.stringResource(MR.strings.updating_library),
            body = null,
            progress = NotificationProgress(0, 0),
            onClick = NotificationResponse.Open(HomeDestination.Library(profile.id)),
            cancel = { queue.value.stop(profile.id) },
        )
    }

    /** What a metadata refresh of [profileId] shows before its first progress. */
    suspend fun startingMetadataProgress(profileId: Long): AppNotification = progressNotification(
        profile(profileId),
        title = context.stringResource(MR.strings.updating_library),
        body = null,
        progress = NotificationProgress(0, 0),
        onClick = null,
        cancel = { metadataUpdateRunner.value.stop() },
    )

    override suspend fun showProgress(profileId: Long, progress: LibraryUpdateProgress) {
        showProgress(profile(profileId), progress)
    }

    // Called from several update coroutines at once; updates closer together than the eye follows are skipped
    @Synchronized
    private fun showProgress(profile: LibraryUpdateNotificationProfile, progress: LibraryUpdateProgress) {
        lastProgress = progress
        if (progress.completed < progress.total && !isProgressDue()) return
        val next = nextInQueue?.let { context.stringResource(MR.strings.notification_library_update_next, it) }
        notifications.post(
            PROGRESS,
            progressNotification(
                profile,
                title = progress.label(context),
                body = listOfNotNull(progress.checking.titles(profile), next).joinToString("\n\n").ifEmpty { null },
                progress = NotificationProgress(progress.completed, progress.total),
                onClick = NotificationResponse.Open(HomeDestination.Library(profile.id)),
                cancel = { queue.value.stop(profile.id) },
            ),
        )
    }

    override suspend fun showNextInQueue(profileId: Long, nextProfileId: Long?) {
        showNextInQueue(profile(profileId), nextProfileId?.let { notificationProfiles.name(it) })
    }

    @Synchronized
    private fun showNextInQueue(profile: LibraryUpdateNotificationProfile, profileName: String?) {
        if (nextInQueue == profileName) return
        nextInQueue = profileName
        val progress = lastProgress ?: return
        lastProgressShown = null
        showProgress(profile, progress)
    }

    override suspend fun showMetadataProgress(profileId: Long, entries: List<Entry>, completed: Int, total: Int) {
        showMetadataProgress(profile(profileId), entries, completed, total)
    }

    @Synchronized
    private fun showMetadataProgress(
        profile: LibraryUpdateNotificationProfile,
        entries: List<Entry>,
        completed: Int,
        total: Int,
    ) {
        if (completed < total && !isProgressDue()) return
        val percent = percentFormatter.format(completed.toFloat() / total)
        notifications.post(
            PROGRESS,
            progressNotification(
                profile,
                title = context.stringResource(MR.strings.notification_updating_progress, percent),
                body = entries.map { it.title }.titles(profile),
                progress = NotificationProgress(completed, total),
                onClick = null,
                cancel = { metadataUpdateRunner.value.stop() },
            ),
        )
    }

    private fun progressNotification(
        profile: LibraryUpdateNotificationProfile,
        title: String,
        body: String?,
        progress: NotificationProgress,
        onClick: NotificationResponse?,
        cancel: suspend () -> Unit,
    ) = AppNotification(
        kind = AppNotificationKind.LIBRARY_PROGRESS,
        title = title,
        body = body,
        subtitle = profile.label,
        progress = progress,
        urgency = NotificationUrgency.Low,
        onClick = onClick,
        actions = listOf(
            NotificationAction(context.stringResource(MR.strings.action_cancel), NotificationResponse.Run(cancel)),
        ),
    )

    /** Answering the warning opens the rules of [rulesProfileId], or the explanation for an update they don't shape. */
    override suspend fun showQueueSizeWarningIfNeeded(
        profileId: Long,
        items: List<LibraryItem>,
        rulesProfileId: Long?,
    ) {
        val warning = notificationFeature.queueWarning(items.map(LibraryItem::entry))
        if (warning == EntryLibraryUpdateQueueWarning.NotRequired) return
        val profile = profile(profileId)
        val help = NotificationResponse.OpenLink(
            websiteLinks.inAppLanguage(LibraryUpdateNotifications.LARGE_UPDATE_HELP_URL),
        )
        val text = if (rulesProfileId != null) {
            platformPresentation.pointer.largeLibraryUpdateWarning
        } else {
            platformPresentation.pointer.largeLibraryUpdateHelpWarning
        }
        notifications.post(
            WARNING,
            AppNotification(
                kind = AppNotificationKind.LIBRARY_PROGRESS,
                title = context.stringResource(MR.strings.label_warning),
                body = context.stringResource(text),
                subtitle = profile.label,
                urgency = NotificationUrgency.Low,
                onClick = rulesProfileId?.let { NotificationResponse.Open(HomeDestination.LibraryUpdateSettings(it)) }
                    ?: help,
                actions = listOfNotNull(
                    NotificationAction(context.stringResource(MR.strings.action_learn_more), help)
                        .takeIf { rulesProfileId != null },
                ),
                timeout = WARNING_TIMEOUT,
            ),
        )
    }

    override suspend fun showUpdateErrors(profileId: Long, failed: Int) {
        if (failed == 0) return
        val profile = profile(profileId)
        notifications.post(
            errorsKey(profile.id),
            AppNotification(
                kind = AppNotificationKind.LIBRARY_ERRORS,
                title = context.pluralStringResource(MR.plurals.notification_update_error, failed, failed),
                body = context.stringResource(platformPresentation.pointer.showErrorsLabel),
                subtitle = profile.label,
                urgency = NotificationUrgency.Low,
                onClick = NotificationResponse.Open(HomeDestination.LibraryUpdateReport(profile.id)),
            ),
        )
    }

    override suspend fun showUpdates(profileId: Long, updates: List<Pair<Entry, List<EntryChapter>>>) {
        val profile = profile(profileId)
        val projection = notificationFeature.project(
            updates.map { (entry, children) -> EntryLibraryUpdateNotificationInput(entry, children) },
        )
        projection.omissions.forEach { omission ->
            logcat(LogPriority.DEBUG) {
                "Library-update notifications omitted ${omission.updateCount} ${omission.type} updates: " +
                    omission.reason
            }
        }
        projection.groups.forEach { showUpdates(profile, it) }
    }

    private suspend fun showUpdates(
        profile: LibraryUpdateNotificationProfile,
        group: EntryLibraryUpdateNotificationGroup,
    ) {
        val kind = LibraryUpdatesNotificationKind(profile.id)
        val titles = group.updates.map { it.visibleEntry.displayTitle.chop(UPDATE_TITLE_LENGTH) }
        val count = context.pluralStringResource(group.summary.text, titles.size, titles.size)
        val summary = AppNotification(
            kind = kind,
            title = context.stringResource(group.summary.title),
            body = when {
                profile.hidesContent -> count
                titles.size == 1 -> titles.single()
                // Some notification services don't scroll a long body
                else -> listOfNotNull(
                    count,
                    *titles.take(LISTED_UPDATES).toTypedArray(),
                    "…".takeIf { titles.size > LISTED_UPDATES },
                ).joinToString("\n")
            },
            subtitle = profile.label,
            publicBody = count,
            onClick = NotificationResponse.Open(HomeDestination.Updates(profile.id)),
        )
        val members = if (profile.hidesContent) {
            emptyMap()
        } else {
            group.updates.associate { update -> entryKey(update.visibleEntry.id) to entryUpdate(profile, kind, update) }
        }
        notifications.postGroup(updatesKey(profile.id), summary, members)
    }

    private suspend fun entryUpdate(
        profile: LibraryUpdateNotificationProfile,
        kind: LibraryUpdatesNotificationKind,
        update: EntryLibraryUpdateNotificationItem,
    ): AppNotification {
        val entry = update.visibleEntry
        val description = listOfNotNull(
            update.typeLabel?.let { context.stringResource(it) },
            context.render(update.description),
        ).joinToLine()
        val childIds = update.children.map(EntryChapter::id)
        return AppNotification(
            kind = kind,
            title = entry.displayTitle,
            body = listOfNotNull(description, update.titles?.let { context.render(it) }).joinToString("\n"),
            subtitle = profile.label,
            image = if (notifications.showsImages) cover(entry) else null,
            onClick = NotificationResponse.Open(
                when (update.destination) {
                    EntryLibraryUpdateNotificationDestination.OPEN_CHILD -> HomeDestination.Chapter(
                        profileId = entry.profileId,
                        entryId = entry.id,
                        ownerEntryId = update.firstUpdate.entry.id,
                        chapterId = update.firstUpdate.children.first().id,
                    )
                    EntryLibraryUpdateNotificationDestination.ENTRY_DETAILS ->
                        HomeDestination.Entry(entry.profileId, entry.id)
                },
            ),
            actions = update.actions.sorted().map { action ->
                when (action) {
                    EntryLibraryUpdateNotificationAction.MARK_CONSUMED -> NotificationAction(
                        context.stringResource(update.markConsumedLabel),
                        NotificationResponse.Apply(
                            NotificationCommand.MarkConsumed(entry.profileId, entry.id, childIds),
                        ),
                    )
                    EntryLibraryUpdateNotificationAction.VIEW_ENTRY -> NotificationAction(
                        context.stringResource(update.viewChildrenLabel),
                        NotificationResponse.Open(HomeDestination.Entry(entry.profileId, entry.id)),
                    )
                    EntryLibraryUpdateNotificationAction.DOWNLOAD -> NotificationAction(
                        context.stringResource(MR.strings.action_download),
                        NotificationResponse.Apply(NotificationCommand.Download(entry.profileId, entry.id, childIds)),
                    )
                }
            },
        )
    }

    /** Takes away what tells of new chapters of [visibleEntryId], as once they were read. */
    fun withdrawUpdates(visibleEntryId: Long) = notifications.withdraw(entryKey(visibleEntryId))

    private suspend fun cover(entry: Entry): Image? {
        val request = ImageRequest.Builder(imageLoaderPlatform.context)
            .data(entry)
            .size(COVER_SIZE)
            .build()
        return imageLoader.execute(request).image
    }

    override fun cancelProgress() {
        notifications.withdraw(PROGRESS)
    }

    private fun isProgressDue(): Boolean {
        val last = lastProgressShown
        if (last != null && last.elapsedNow() < PROGRESS_INTERVAL) return false
        lastProgressShown = TimeSource.Monotonic.markNow()
        return true
    }

    private fun List<String>.titles(profile: LibraryUpdateNotificationProfile): String? =
        takeUnless { profile.hidesContent }?.joinToString("\n") { it.chop(PROGRESS_TITLE_LENGTH) }?.ifEmpty { null }

    companion object {
        // One for every profile, as the queue runs one update at a time
        val PROGRESS = NotificationKey("library-update-progress")
        private val WARNING = NotificationKey("library-update-warning")

        private fun errorsKey(profileId: Long) = NotificationKey("library-update-errors", "$profileId")

        private fun updatesKey(profileId: Long) = NotificationKey("library-updates", "$profileId")

        private fun entryKey(entryId: Long) = NotificationKey("library-update-entry", "$entryId")

        private const val PROGRESS_TITLE_LENGTH = 40
        private const val UPDATE_TITLE_LENGTH = 45
        private const val LISTED_UPDATES = 5
        private const val COVER_SIZE = 192
        private val PROGRESS_INTERVAL = 500.milliseconds
        private val WARNING_TIMEOUT = 30.seconds
    }
}

private fun PlatformContext.render(text: EntryLibraryUpdateNotificationText): String = when (text) {
    is EntryLibraryUpdateNotificationText.StringText -> stringResource(text.resource, *text.arguments.toTypedArray())
    is EntryLibraryUpdateNotificationText.PluralText ->
        pluralStringResource(text.resource, text.quantity, *text.arguments.toTypedArray())
}
