package eu.kanade.presentation.library.update

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import app.katari.core.platform.PlatformContext
import app.katari.core.platform.currentPlatformContext
import app.katari.presentation.kit.feedback.SnackbarDuration
import app.katari.presentation.kit.feedback.SnackbarHostState
import app.katari.presentation.kit.mascot.PonFace
import kotlinx.coroutines.launch
import tachiyomi.domain.library.service.LibraryUpdateQueue
import tachiyomi.domain.library.update.model.LibraryUpdateOutcomeCounts
import tachiyomi.domain.library.update.model.LibraryUpdateStart
import tachiyomi.i18n.*
import tachiyomi.i18n.platform.pluralStringResource
import tachiyomi.i18n.platform.stringResource

/**
 * Starts library updates from a screen, saying in a snackbar when the update has to wait for another profile's or one
 * is already running. Screens without their own summary of the latest update use
 * [rememberReportingLibraryUpdateStarter], which also sums a started update up once it finishes and offers to check
 * what the rules skipped.
 */
class LibraryUpdateStarter internal constructor(
    private val onStarted: (updateId: String) -> Unit,
    private val onQueued: (aheadProfileName: String) -> Unit,
    private val onRefused: () -> Unit,
) {
    /** @return whether the update was started or queued. */
    suspend fun start(start: suspend () -> LibraryUpdateStart): Boolean {
        return when (val result = start()) {
            is LibraryUpdateStart.Started -> {
                onStarted(result.updateId)
                true
            }
            is LibraryUpdateStart.Queued -> {
                onStarted(result.updateId)
                onQueued(result.aheadProfileName)
                true
            }
            LibraryUpdateStart.AlreadyQueued -> {
                onRefused()
                false
            }
        }
    }
}

/**
 * @param onViewRunning opens the report of the update already running when one is refused for it; null where the
 * report is open already.
 */
@Composable
fun rememberLibraryUpdateStarter(
    snackbarHostState: SnackbarHostState,
    onViewRunning: (() -> Unit)?,
): LibraryUpdateStarter = rememberStarter(snackbarHostState, onStarted = {}, onViewRunning = onViewRunning)

/**
 * @param onViewRunning opens the report of the update already running when one is refused for it.
 */
@Composable
fun rememberReportingLibraryUpdateStarter(
    snackbarHostState: SnackbarHostState,
    updateQueue: LibraryUpdateQueue,
    onViewRunning: () -> Unit,
): LibraryUpdateStarter {
    val scope = rememberCoroutineScope()
    var awaitedUpdateId by rememberSaveable { mutableStateOf<String?>(null) }
    val starter = rememberStarter(
        snackbarHostState,
        onStarted = { awaitedUpdateId = it },
        onViewRunning = onViewRunning,
    )
    LibraryUpdateResultSnackbar(
        updateId = awaitedUpdateId,
        updateQueue = updateQueue,
        snackbarHostState = snackbarHostState,
        onShown = { awaitedUpdateId = null },
        onCheckSkipped = { entryIds ->
            scope.launch { val _ = starter.start { updateQueue.startSelection(entryIds) } }
        },
    )
    return starter
}

@Composable
private fun rememberStarter(
    snackbarHostState: SnackbarHostState,
    onStarted: (updateId: String) -> Unit,
    onViewRunning: (() -> Unit)?,
): LibraryUpdateStarter {
    val context = currentPlatformContext()
    val scope = rememberCoroutineScope()
    val currentOnStarted by rememberUpdatedState(onStarted)
    val currentOnViewRunning by rememberUpdatedState(onViewRunning)
    return remember(snackbarHostState) {
        LibraryUpdateStarter(
            onStarted = { currentOnStarted(it) },
            onQueued = { aheadProfileName ->
                scope.launch {
                    snackbarHostState.showSnackbar(
                        context.stringResource(MR.strings.library_update_queued, aheadProfileName),
                    )
                }
            },
            onRefused = {
                scope.launch {
                    val view = currentOnViewRunning
                    val picked = snackbarHostState.showSnackbar(
                        message = context.stringResource(MR.strings.update_already_running),
                        actionLabel = view?.let { context.stringResource(MR.strings.library_update_view_running) },
                    )
                    if (picked) view?.invoke()
                }
            },
        )
    }
}

@Composable
private fun LibraryUpdateResultSnackbar(
    updateId: String?,
    updateQueue: LibraryUpdateQueue,
    snackbarHostState: SnackbarHostState,
    onShown: () -> Unit,
    onCheckSkipped: (entryIds: List<Long>) -> Unit,
) {
    val context = currentPlatformContext()
    val currentOnShown by rememberUpdatedState(onShown)
    val currentOnCheckSkipped by rememberUpdatedState(onCheckSkipped)
    LaunchedEffect(updateId) {
        if (updateId == null) return@LaunchedEffect
        val result = updateQueue.awaitResult(updateId)
        val picked = snackbarHostState.showSnackbar(
            message = context.libraryUpdateResultMessage(result.counts),
            actionLabel = context.stringResource(MR.strings.library_update_check_skipped).takeIf {
                result.counts.skipped > 0
            },
            withDismissAction = true,
            duration = SnackbarDuration.Long,
            mascot = result.counts.resultFace(),
        )
        // Clearing the request restarts this effect, so it has to wait until the snackbar is done.
        currentOnShown()
        if (picked) currentOnCheckSkipped(result.skippedEntryIds)
    }
}

private fun LibraryUpdateOutcomeCounts.resultFace(): PonFace = when {
    failed > 0 -> PonFace.Worried
    newChapters > 0 -> PonFace.Delighted
    else -> PonFace.Asleep
}

private fun PlatformContext.libraryUpdateResultMessage(counts: LibraryUpdateOutcomeCounts): String {
    val nothingChecked = counts.checked == 0
    val headline = stringResource(
        if (nothingChecked) MR.strings.library_update_nothing_checked else MR.strings.library_update_done,
    )
    // Switched-off entries are left out by the user's own choice, so they are only worth naming when they are why a
    // refresh, such as one of a switched-off category's page, checked nothing.
    val switchedOff = counts.switchedOff.takeIf { nothingChecked && it > 0 }?.let {
        pluralStringResource(MR.plurals.library_update_switched_off, it, it)
    }
    return (listOf(headline) + libraryUpdateOutcomeCounts(counts) + listOfNotNull(switchedOff)).joinToString(" · ")
}
