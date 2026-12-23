package app.katari.entry.interactions.download

import app.katari.core.platform.PlatformContext
import app.katari.entry.interactions.merge.EntryMergeDownloadOwnershipProjection
import app.katari.entry.interactions.merge.EntryMergeSubject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import tachiyomi.i18n.*
import kotlin.time.Duration.Companion.seconds

/** Turns the download queue's state and warnings into what [presenter] shows, from [start] on. */
internal class EntryDownloadNotificationManager(
    context: PlatformContext,
    private val downloads: EntryDownloadRuntimeCoordinator,
    private val conditions: EntryDownloadConditions,
    private val ownership: EntryMergeDownloadOwnershipProjection,
    private val presenter: EntryDownloadNotificationPresenter,
    private val scope: CoroutineScope,
    private val messageResolver: (EntryDownloadMessage) -> String = { it.resolve(context) },
) {
    private var started = false

    // The failures the last notification told of, so that only new ones bring it back
    private var told: Map<EntryDownloadIdentity, EntryDownloadFailure> = emptyMap()

    fun start() {
        if (started) return
        started = true

        scope.launch {
            downloads.warnings().collect { warning ->
                presenter.showWarning(
                    reason = messageResolver(warning.message),
                    timeoutMillis = warning.timeoutMillis,
                    helpUrl = warning.helpUrl,
                )
            }
        }
        scope.launch {
            downloads.state
                .distinctUntilChanged()
                .collect(::renderState)
        }
        scope.launch {
            downloads.state
                .map { state -> state.items.filter { it.state == EntryDownloadState.ERROR } }
                .distinctUntilChanged()
                .conflate()
                .collect { failed ->
                    renderFailures(failed)
                    // A source that is down fails its chapters one right after the other
                    delay(FAILURES_INTERVAL)
                }
        }
    }

    private suspend fun renderState(state: EntryDownloadRuntimeState) {
        val pending = state.items.filter { it.state != EntryDownloadState.ERROR }
        val profiles = state.items.mapTo(HashSet(), EntryDownloadQueueItem::profileId)
        val waitingFor = state.waitingFor
        when {
            pending.isEmpty() -> presenter.onComplete()
            state.isPaused -> presenter.showPaused(profiles)
            waitingFor != null ->
                presenter.showWaiting(EntryDownloadWaitingNotification(waitingFor, pending.size, profiles))
            state.isRunning -> pending.firstOrNull { it.state == EntryDownloadState.DOWNLOADING }?.let {
                showProgress(it, profiles)
            }
            else -> presenter.onComplete()
        }
    }

    private suspend fun showProgress(item: EntryDownloadQueueItem, queue: Set<Long>) {
        val progressText = item.presentation.description()?.let(messageResolver)
        val subtitle = listOfNotNull(item.subtitle?.takeIf(String::isNotBlank), progressText)
            .joinToString(" • ")
            .ifBlank { null }
        presenter.showProgress(
            EntryDownloadProgressNotification(
                destination = item.destination(),
                title = item.title,
                text = subtitle,
                hiddenTitle = progressText,
                maximum = item.progressMax.coerceAtLeast(1),
                current = item.progress,
                indeterminate = item.progress <= 0,
                queue = queue,
            ),
        )
    }

    // What failed because the storage location went away is about to wait for it instead
    private suspend fun renderFailures(failed: List<EntryDownloadQueueItem>) {
        val failures = failed.associate { it.identity to it.failure() }
        val hasNew = failures.any { (identity, failure) -> told[identity] != failure }
        when {
            hasNew && conditions.isStorageUnusable() -> return
            hasNew -> presenter.showFailures(
                failed.map { item ->
                    EntryDownloadFailureNotification(
                        destination = item.destination(),
                        title = item.title,
                        child = item.subtitle?.takeIf(String::isNotBlank),
                        failure = item.failure(),
                    )
                },
            )
            // Some are retried or removed, so it counts too many; bringing it back with fewer would alert again
            failures.size < told.size -> presenter.withdrawFailures()
        }
        told = failures
    }

    // One that stopped because another failed has no reason of its own
    private fun EntryDownloadQueueItem.failure(): EntryDownloadFailure =
        presentation.failure ?: EntryDownloadFailure.Known(MR.strings.download_notifier_unknown_error)

    private suspend fun EntryDownloadQueueItem.destination(): EntryDownloadEntryIdentity {
        val owner = ownership.resolveDownloadOwners(EntryMergeSubject(profileId, entryId))
        return EntryDownloadEntryIdentity(
            profileId = owner.profileId,
            entryType = entryType,
            entryId = owner.visibleEntryId,
        )
    }

    private companion object {
        val FAILURES_INTERVAL = 1.seconds
    }
}

private val EntryDownloadRuntimeState.items: List<EntryDownloadQueueItem>
    get() = queue.flatMap(EntryDownloadQueueGroup::items)
