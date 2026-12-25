package eu.kanade.tachiyomi.ui.entry.refresh

import app.katari.core.platform.PlatformContext
import app.katari.entry.interactions.presentation.EntryTypePresentationFeature
import app.katari.entry.interactions.source.EntrySourceRefreshFailure
import app.katari.entry.interactions.source.EntrySourceRefreshFeature
import app.katari.entry.interactions.source.EntrySourceRefreshRequest
import app.katari.entry.interactions.source.EntrySourceRefreshResult
import app.katari.entry.interactions.source.EntryWebViewFeature
import app.katari.entry.interactions.source.EntryWebViewResolution
import app.katari.entry.ui.source.label
import app.katari.presentation.kit.feedback.SnackbarDuration
import app.katari.presentation.kit.feedback.SnackbarHostState
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import eu.kanade.presentation.entry.entryTypePresentation
import eu.kanade.tachiyomi.ui.entry.EntryStateAccess
import eu.kanade.tachiyomi.ui.entry.chapters.EntryMergeVersionFailure
import eu.kanade.tachiyomi.ui.entry.members.EntryMembers
import eu.kanade.tachiyomi.ui.webview.WebViewDestination
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import logcat.LogPriority
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.source.service.SourceErrorMessages
import tachiyomi.domain.source.service.SourceFix
import tachiyomi.i18n.*
import tachiyomi.i18n.platform.pluralStringResource
import tachiyomi.i18n.platform.stringResource

/**
 * Fetching the details and chapters of every member an entry screen covers from their sources. One refresh runs at a
 * time and the screen shows it running. A member that fails doesn't stop the others: the refresh ends with one message
 * for all failures. A single failure offers the failing member's page in WebView, where the app has one, so a site's
 * bot check or login can be passed, or what the source says it needs of the person first, such as signing in; several
 * offer to show where each failure is listed, with its own WebView and Retry.
 */
@AssistedInject
class EntrySourceRefresh(
    @Assisted private val scope: CoroutineScope,
    @Assisted private val context: PlatformContext,
    @Assisted private val snackbarHostState: SnackbarHostState,
    @Assisted private val state: EntryStateAccess,
    @Assisted private val members: EntryMembers,
    private val sourceRefreshFeature: EntrySourceRefreshFeature,
    private val entryTypePresentationFeature: EntryTypePresentationFeature,
    private val webViewFeature: EntryWebViewFeature,
    private val webViewDestination: WebViewDestination,
    private val errorMessages: SourceErrorMessages,
) {

    @AssistedFactory
    fun interface Factory {
        fun create(
            scope: CoroutineScope,
            context: PlatformContext,
            snackbarHostState: SnackbarHostState,
            state: EntryStateAccess,
            members: EntryMembers,
        ): EntrySourceRefresh
    }

    private var job: Job? = null

    private val webViewRequests = Channel<FailedSourcePage>(Channel.CONFLATED)

    /** Pages the user asked to open from a failure's message. */
    val webViewOpenings: Flow<FailedSourcePage> = webViewRequests.receiveAsFlow()

    private val fixRequests = Channel<SourceFix>(Channel.CONFLATED)

    /** What the user asked to give a source that needs it, after which the entry is refreshed again. */
    val fixOpenings: Flow<SourceFix> = fixRequests.receiveAsFlow()

    private val failureReveals = Channel<List<Long>>(Channel.CONFLATED)

    /** The members whose failures the user asked to see, from the message about several. */
    val failuresToReveal: Flow<List<Long>> = failureReveals.receiveAsFlow()

    /** Whether a failed member's page can open in WebView here. */
    val opensWebView: Boolean
        get() = webViewDestination.isAvailable

    fun fetchAll(manualFetch: Boolean = true) {
        launch(manualFetch = manualFetch, fetchInfo = true, fetchChapters = true)
    }

    @IgnorableReturnValue
    fun launch(manualFetch: Boolean, fetchInfo: Boolean, fetchChapters: Boolean): Job {
        job?.cancel()
        return scope.launchIO {
            state.update { it.copy(isRefreshingData = true) }
            try {
                job = coroutineContext[Job]
                fetch(
                    manualFetch = manualFetch,
                    fetchDetails = fetchInfo,
                    fetchChapters = fetchChapters,
                )
            } finally {
                if (job === coroutineContext[Job]) {
                    job = null
                    state.update { it.copy(isRefreshingData = false) }
                }
            }
        }.also { job = it }
    }

    /** Refreshes the chapters of one member again, such as one whose last refresh failed. */
    fun retry(memberId: Long) {
        scope.launchIO {
            val member = members.entry(memberId) ?: return@launchIO
            refreshMember(member, manualFetch = true, fetchDetails = false, fetchChapters = true)
                ?.let { reportFailures(listOf(it)) }
        }
    }

    /** Opens a member's page in WebView, such as to pass the bot check its refresh failed on. */
    fun openWebView(memberId: Long) {
        scope.launchIO {
            val member = members.entry(memberId) ?: return@launchIO
            val webView = webViewFeature.resolveEntry(member) as? EntryWebViewResolution.Available ?: return@launchIO
            webViewRequests.trySend(FailedSourcePage(member, webView))
        }
    }

    /** Opens what the member's last refresh failed for want of. */
    fun openFix(memberId: Long) {
        state.loaded?.refreshFailures?.get(memberId)?.fix?.let(fixRequests::trySend)
    }

    suspend fun await() {
        val refreshJob = job
        if (refreshJob?.isActive == true) {
            refreshJob.join()
        }
    }

    private suspend fun fetch(
        manualFetch: Boolean,
        fetchDetails: Boolean,
        fetchChapters: Boolean,
    ) {
        if (state.loaded == null) return
        val failures = mutableListOf<MemberFailure>()
        try {
            // Refreshing a merged entry can bring in members, which are refreshed in the same pass
            val refreshed = mutableSetOf<Long>()
            while (true) {
                val membersToRefresh = members.toRefreshFromSource(manualFetch, state.loaded?.entry)
                    .filter { refreshed.add(it.id) }
                if (membersToRefresh.isEmpty()) break
                for (memberEntry in membersToRefresh) {
                    refreshMember(memberEntry, manualFetch, fetchDetails, fetchChapters)?.let(failures::add)
                }
            }
        } catch (_: CancellationException) {
            return
        } catch (e: Exception) {
            logcat(LogPriority.ERROR, e)
            showFailure(errorMessages.message(context, e))
            return
        }
        reportFailures(failures)
    }

    /** Refreshes [member] from its source; the failure, if it fails. */
    private suspend fun refreshMember(
        member: Entry,
        manualFetch: Boolean,
        fetchDetails: Boolean,
        fetchChapters: Boolean,
    ): MemberFailure? {
        val failure = fetchMember(member, manualFetch, fetchDetails, fetchChapters)
        state.update {
            it.copy(
                refreshFailures = if (failure == null) {
                    it.refreshFailures - member.id
                } else {
                    it.refreshFailures + (member.id to EntryRefreshFailure(failure.fix))
                },
            ).rebuildChapterPresentation()
        }
        return failure
    }

    private suspend fun fetchMember(
        member: Entry,
        manualFetch: Boolean,
        fetchDetails: Boolean,
        fetchChapters: Boolean,
    ): MemberFailure? {
        val result = sourceRefreshFeature.refresh(
            EntrySourceRefreshRequest(
                entry = member,
                fetchDetails = fetchDetails,
                fetchChildren = fetchChapters,
                manual = manualFetch,
            ),
        )
        return when (result) {
            is EntrySourceRefreshResult.Refreshed -> null
            is EntrySourceRefreshResult.SourceUnavailable -> {
                MemberFailure(member, context.stringResource(MR.strings.loader_not_implemented_error), webView = false)
            }
            is EntrySourceRefreshResult.Failed -> when (val reason = result.reason) {
                EntrySourceRefreshFailure.NoChildren -> MemberFailure(
                    member,
                    context.stringResource(
                        state.loaded?.entry?.type.entryTypePresentation(
                            entryTypePresentationFeature,
                        ).noChildrenFoundLabel,
                    ),
                )
                is EntrySourceRefreshFailure.Operation -> {
                    logcat(LogPriority.ERROR, reason.error)
                    MemberFailure(
                        member,
                        errorMessages.message(context, reason.error, member.source),
                        fix = errorMessages.fix(reason.error, member.source),
                    )
                }
            }
        }
    }

    /**
     * One message for every member that failed: a merge names the failing member's source, and several failures offer
     * to show where each one is listed.
     */
    private fun reportFailures(failures: List<MemberFailure>) {
        val loaded = state.loaded ?: return
        val failure = failures.singleOrNull()
        when {
            failures.isEmpty() -> Unit
            // A sign-in message names the source already
            failure != null && (loaded.memberIds.size <= 1 || failure.fix is SourceFix.SignIn) ->
                showFailure(failure.message, failure)
            failure != null -> {
                val name = loaded.memberSourceNameById[failure.member.id]
                    ?: loaded.memberTitleById[failure.member.id]
                    ?: failure.member.displayTitle
                showFailure(context.stringResource(MR.strings.name_value, name, failure.message), failure)
            }
            else -> scope.launch {
                val picked = snackbarHostState.showSnackbar(
                    message = context.pluralStringResource(
                        MR.plurals.merge_refresh_failures,
                        failures.size,
                        failures.size,
                    ),
                    actionLabel = context.stringResource(MR.strings.action_show),
                    duration = SnackbarDuration.Long,
                    withDismissAction = true,
                )
                if (picked) failureReveals.trySend(failures.map { it.member.id })
            }
        }
    }

    private fun MemberFailure.entryPage(): FailedSourcePage? {
        if (!webView || !webViewDestination.isAvailable) return null
        val page = webViewFeature.resolveEntry(member) as? EntryWebViewResolution.Available ?: return null
        return FailedSourcePage(member, page)
    }

    private fun showFailure(message: String, failure: MemberFailure? = null) {
        val fix = failure?.fix
        val page = if (fix == null) failure?.entryPage() else null
        val action = when {
            fix != null -> context.stringResource(fix.label)
            page != null -> context.stringResource(MR.strings.action_web_view)
            else -> null
        }
        scope.launch {
            if (action == null) {
                snackbarHostState.showSnackbar(message = message)
                return@launch
            }
            val picked = snackbarHostState.showSnackbar(
                message = message,
                actionLabel = action,
                duration = SnackbarDuration.Long,
                withDismissAction = true,
            )
            if (!picked) return@launch
            fix?.let(fixRequests::trySend)
            page?.let(webViewRequests::trySend)
        }
    }
}

class FailedSourcePage(val entry: Entry, val webView: EntryWebViewResolution.Available)

/** Why a member's last refresh got nothing: with [fix], its source answers once the person has done that. */
class EntryRefreshFailure(val fix: SourceFix?)

/** These failures with what their members' sources need of the person, which only a refresh from the page tells. */
fun Map<Long, EntryMergeVersionFailure>.withFixes(
    refreshFailures: Map<Long, EntryRefreshFailure>,
): Map<Long, EntryMergeVersionFailure> = mapValues { (memberId, failure) ->
    failure.copy(fix = refreshFailures[memberId]?.fix)
}

/** A member a refresh couldn't fetch, and whether its page may hold what fixes it, such as a bot check. */
private class MemberFailure(
    val member: Entry,
    val message: String,
    val webView: Boolean = true,
    val fix: SourceFix? = null,
)
