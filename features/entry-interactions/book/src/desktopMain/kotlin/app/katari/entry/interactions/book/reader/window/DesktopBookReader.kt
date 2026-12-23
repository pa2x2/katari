package app.katari.entry.interactions.book.reader.window

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import app.katari.core.platform.PlatformContext
import app.katari.core.platform.currentPlatformContext
import app.katari.core.platform.power.ScreenIdleInhibitor
import app.katari.core.platform.share.LinkSharing
import app.katari.entry.interactions.book.document.reader.BookDocumentReaderContent
import app.katari.entry.interactions.book.document.reader.BookDocumentReaderController
import app.katari.entry.interactions.book.document.reader.BookDocumentReaderHost
import app.katari.entry.interactions.book.document.reader.BookDocumentReaderProcessor
import app.katari.entry.interactions.book.document.reader.BookDocumentReaderSessionViewModel
import app.katari.entry.interactions.book.document.reader.settings.BookDocumentReaderPreferences
import app.katari.entry.interactions.book.processor.BookReaderRequest
import app.katari.entry.interactions.book.reader.BookReaderDependencies
import app.katari.entry.interactions.book.reader.BookReaderHostContent
import app.katari.entry.interactions.book.reader.BookReaderHostController
import app.katari.entry.interactions.reader.window.BookReader
import app.katari.entry.interactions.reader.window.BookReaderNavigation
import app.katari.entry.interactions.reader.window.BookReaderWindowRequest
import app.katari.entry.interactions.source.EntryChildWebViewActions
import app.katari.entry.viewer.chrome.ui.window.KeepScreenAwake
import app.katari.entry.viewer.chrome.ui.window.ViewerFullScreen
import app.katari.entry.viewer.chrome.ui.window.rememberReaderPointer
import app.katari.presentation.kit.feedback.rememberScreenMessages
import app.katari.presentation.kit.window.LocalWindowFullScreen
import app.katari.presentation.kit.window.ReportScreenTitle
import dev.zacsweers.metro.Inject
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * The desktop's [BookReader]: the shared open flow, then the shared reader, as Android's two activities host them. It
 * takes the keyboard ([BookReaderKeys]), hides the mouse pointer while it rests over the book ([rememberReaderPointer]),
 * offers the window's full screen, keeps the screen awake as the reader's setting says, shows a guide to the mouse and
 * keys the first time it opens in a profile ([BookReaderInputGuide]), and names the book and chapter in the window's
 * title while it fills the window.
 */
@Inject
internal class DesktopBookReader(
    private val dependencies: BookReaderDependencies,
    private val preferences: BookDocumentReaderPreferences,
    private val screenIdleInhibitor: ScreenIdleInhibitor,
    private val linkSharing: LinkSharing,
) : BookReader {
    @Composable
    override fun Content(request: BookReaderWindowRequest, navigation: BookReaderNavigation) {
        val latestNavigation by rememberUpdatedState(navigation)
        val context = currentPlatformContext()
        // Kept by the screen showing the reader, which leaves composition while a screen opened over it shows. A
        // window's reader never outlives the app, so nothing is restored into it.
        val retainedSessions = viewModel { BookDocumentReaderSessionViewModel(SavedStateHandle()) }
        var opened by remember(request) {
            // Back from a screen opened over it, the reader takes up its retained sessions as Android's recreated
            // activity does, without going through the open flow again
            val retained = OpenedBook(BookReaderRequest(request.entryId, request.chapterId), sessionToken = null)
                .takeIf { retainedSessions.currentSession() != null }
            mutableStateOf(retained)
        }
        ViewerFullScreen(LocalWindowFullScreen.current) {
            val book = opened
            if (book != null) {
                Reader(book, retainedSessions, context, latestNavigation)
            } else {
                OpenFlow(request, context, latestNavigation) { opened = it }
            }
        }
    }

    @Composable
    private fun OpenFlow(
        request: BookReaderWindowRequest,
        context: PlatformContext,
        navigation: BookReaderNavigation,
        onOpened: (OpenedBook) -> Unit,
    ) {
        val scope = rememberCoroutineScope()
        val controller = remember(request) {
            BookReaderHostController(
                request = BookReaderRequest(request.entryId, request.chapterId),
                dependencies = dependencies,
                context = context,
                scope = scope,
                onOpened = { processor, openedRequest, sessionToken ->
                    check(processor.id == BookDocumentReaderProcessor.PROCESSOR_ID) {
                        "Book reader ${processor.id} has no desktop reader"
                    }
                    onOpened(OpenedBook(openedRequest, sessionToken))
                },
            )
        }
        LaunchedEffect(controller) { controller.start() }
        BookReaderHostContent(
            controller = controller,
            onClose = navigation::close,
            onOpenWebView = { sourceChapter, webView ->
                webViewActions(navigation).openPage(context, webView, sourceChapter.owner.displayTitle)
            },
            onOpenSignIn = webViewActions(navigation).signInOpener,
        )
    }

    @Composable
    private fun Reader(
        book: OpenedBook,
        retainedSessions: BookDocumentReaderSessionViewModel,
        context: PlatformContext,
        navigation: BookReaderNavigation,
    ) {
        var generation by remember { mutableIntStateOf(0) }
        key(generation) {
            val scope = rememberCoroutineScope()
            val messages = rememberScreenMessages()
            val reopening = remember { ReopenFlag() }
            val host = remember(context) {
                val webViewActions = webViewActions(navigation)
                BookDocumentReaderHost(
                    context = context,
                    webViewActions = webViewActions.offered,
                    showMessage = { message -> messages.show(message) },
                    onClose = navigation::close,
                    onOpenEntry = { navigation.openEntry(book.request.entryId) },
                    onOpenRelated = navigation::openRelatedEntry,
                    onChildWebViewAction = { action, resolution, title ->
                        webViewActions.perform(context, action, resolution, title)
                    },
                    onOpenDefaultSettings = navigation::openReaderSettings,
                    onOpenTextRules = navigation::openTextRules,
                    onReopen = {
                        reopening.value = true
                        generation++
                    },
                    // Only Android's floating selection toolbar has to keep clear of the popup.
                    onTranslationPopupBoundsChanged = {},
                )
            }
            val controller = remember(host) {
                BookDocumentReaderController(
                    request = book.request,
                    sessionToken = book.sessionToken,
                    retainedSessions = retainedSessions,
                    dependencies = dependencies,
                    host = host,
                    scope = scope,
                )
            }
            LaunchedEffect(controller) { controller.start() }
            DisposableEffect(controller) {
                onDispose(controller::close)
            }
            FollowLifecycle(controller, persistOnLeave = { !reopening.value })
            KeepScreenAwake(
                active = controller.keepsScreenAwake,
                reason = stringResource(MR.strings.reader_keeps_screen_awake),
                inhibitor = screenIdleInhibitor,
            )
            ReportScreenTitle(
                controller.readerState?.let { state ->
                    if (state.singleTitle) state.entryTitle else "${state.entryTitle} · ${state.window.current.name}"
                },
            )
            val state = controller.readerState
            val guideDue = bookInputGuideDue(preferences, shown = state != null)
            // Nothing but the book shows: no menu, and no sheet or dialog, which back would close
            val overBook = state != null && !state.chromeVisible && !controller.handlesBack &&
                controller.pendingHiddenText == null
            val pointer = rememberReaderPointer(hidesWhenStill = overBook && !guideDue, zoomsAboutPointer = false)
            Box(modifier = Modifier.fillMaxSize().then(pointer)) {
                BookDocumentReaderContent(controller, host, dependencies)
                BookReaderKeys(controller, LocalWindowFullScreen.current, enabled = state != null && !guideDue)
                if (guideDue) BookReaderInputGuide(preferences)
            }
        }
    }

    private fun webViewActions(navigation: BookReaderNavigation) = EntryChildWebViewActions(
        linkOpener = dependencies.linkOpener,
        linkSharing = linkSharing,
        openWebView = navigation::openWebView.takeIf { navigation.webViewAvailable },
    )
}

/** The chapter the reader opens, and the session the open flow prepared for it, claimed with [sessionToken]. */
private data class OpenedBook(val request: BookReaderRequest, val sessionToken: String?)

/** Set as the reader reopens for changed text rules, which saved where it was already. */
private class ReopenFlag {
    var value = false
}

/**
 * Tells [controller] when the screen showing the reader comes and goes, as Android's activity does. Leaving the
 * screen saves where the reader is, unless [persistOnLeave] says it was saved already.
 */
@Composable
private fun FollowLifecycle(controller: BookDocumentReaderController, persistOnLeave: () -> Boolean) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle, controller) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> controller.onResume()
                Lifecycle.Event.ON_PAUSE -> controller.onPause()
                Lifecycle.Event.ON_STOP -> controller.onStop(persist = true)
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
                controller.onStop(persist = persistOnLeave())
            }
        }
    }
}
