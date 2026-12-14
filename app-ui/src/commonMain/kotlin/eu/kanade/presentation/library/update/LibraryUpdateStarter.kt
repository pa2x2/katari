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
import app.katari.presentation.kit.feedback.MascotSnackbarVisuals
import app.katari.presentation.kit.feedback.SnackbarDuration
import app.katari.presentation.kit.feedback.SnackbarHostState
import app.katari.presentation.kit.feedback.SnackbarResult
import app.katari.presentation.kit.mascot.PonFace
import app.katari.ui.di.LocalAppUiGraph
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import tachiyomi.domain.library.update.model.LibraryUpdateRunSummary
import tachiyomi.domain.library.update.model.LibraryUpdateStart
import tachiyomi.domain.library.update.model.subscribeLatestSummary
import tachiyomi.i18n.*
import tachiyomi.i18n.platform.pluralStringResource
import tachiyomi.i18n.platform.stringResource
import kotlin.time.Clock

/**
 * Starts library updates from a screen, saying in a snackbar when the update has to wait for another profile's or one
 * is already running. Screens without their own summary of the latest update use
 * [rememberReportingLibraryUpdateStarter], which also sums a started update up once it finishes and offers to check
 * what the rules skipped.
 */
class LibraryUpdateStarter internal constructor(
    private val onStarted: (requestedAt: Long) -> Unit,
    private val onQueued: (aheadProfileName: String) -> Unit,
    private val onRefused: () -> Unit,
) {
    /** @return whether the update was started or queued. */
    suspend fun start(start: suspend () -> LibraryUpdateStart): Boolean {
        val requestedAt = Clock.System.now().toEpochMilliseconds()
        return when (val result = start()) {
            LibraryUpdateStart.Started -> {
                onStarted(requestedAt)
                true
            }
            is LibraryUpdateStart.Queued -> {
                onStarted(requestedAt)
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
 * @param startSkippedOfLatest starts an update of the entries the latest one skipped.
 */
@Composable
fun rememberReportingLibraryUpdateStarter(
    snackbarHostState: SnackbarHostState,
    onViewRunning: () -> Unit,
    startSkippedOfLatest: suspend () -> LibraryUpdateStart,
): LibraryUpdateStarter {
    val scope = rememberCoroutineScope()
    // Only an update that began after the request counts, so an earlier run's result is never reported as this one's.
    var awaitedRequestedAt by rememberSaveable { mutableStateOf<Long?>(null) }
    val starter = rememberStarter(
        snackbarHostState,
        onStarted = { awaitedRequestedAt = it },
        onViewRunning = onViewRunning,
    )
    val currentStartSkippedOfLatest by rememberUpdatedState(startSkippedOfLatest)
    LibraryUpdateResultSnackbar(
        requestedAt = awaitedRequestedAt,
        snackbarHostState = snackbarHostState,
        onShown = { awaitedRequestedAt = null },
        onCheckSkipped = { scope.launch { val _ = starter.start(currentStartSkippedOfLatest) } },
    )
    return starter
}

@Composable
private fun rememberStarter(
    snackbarHostState: SnackbarHostState,
    onStarted: (requestedAt: Long) -> Unit,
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
                    val result = snackbarHostState.showSnackbar(
                        message = context.stringResource(MR.strings.update_already_running),
                        actionLabel = view?.let { context.stringResource(MR.strings.library_update_view_running) },
                    )
                    if (result == SnackbarResult.ActionPerformed) view?.invoke()
                }
            },
        )
    }
}

@Composable
private fun LibraryUpdateResultSnackbar(
    requestedAt: Long?,
    snackbarHostState: SnackbarHostState,
    onShown: () -> Unit,
    onCheckSkipped: () -> Unit,
) {
    val context = currentPlatformContext()
    val graph = LocalAppUiGraph.current
    val reportRepository = remember { graph.libraryUpdateReportRepository }
    val currentOnShown by rememberUpdatedState(onShown)
    val currentOnCheckSkipped by rememberUpdatedState(onCheckSkipped)
    LaunchedEffect(requestedAt) {
        if (requestedAt == null) return@LaunchedEffect
        val summary = reportRepository.subscribeLatestSummary()
            .filterNotNull()
            .first { it.run.startedAt >= requestedAt && !it.isRunning }
        val result = snackbarHostState.showSnackbar(
            MascotSnackbarVisuals(
                message = context.libraryUpdateResultMessage(summary),
                mascot = summary.resultFace(),
                actionLabel = context.stringResource(MR.strings.library_update_check_skipped).takeIf {
                    summary.skipped > 0
                },
                withDismissAction = true,
                duration = SnackbarDuration.Long,
            ),
        )
        // Clearing the request restarts this effect, so it has to wait until the snackbar is done.
        currentOnShown()
        if (result == SnackbarResult.ActionPerformed) currentOnCheckSkipped()
    }
}

private fun LibraryUpdateRunSummary.resultFace(): PonFace = when {
    failed > 0 -> PonFace.Worried
    newChapters > 0 -> PonFace.Delighted
    else -> PonFace.Asleep
}

private fun PlatformContext.libraryUpdateResultMessage(summary: LibraryUpdateRunSummary): String {
    val nothingChecked = summary.checked == 0
    val headline = stringResource(
        if (nothingChecked) MR.strings.library_update_nothing_checked else MR.strings.library_update_done,
    )
    // Switched-off entries are left out by the user's own choice, so they are only worth naming when they are why a
    // refresh, such as one of a switched-off category's page, checked nothing.
    val switchedOff = summary.switchedOff.takeIf { nothingChecked && it > 0 }?.let {
        pluralStringResource(MR.plurals.library_update_switched_off, it, it)
    }
    return (listOf(headline) + libraryUpdateOutcomeCounts(summary) + listOfNotNull(switchedOff)).joinToString(" · ")
}
