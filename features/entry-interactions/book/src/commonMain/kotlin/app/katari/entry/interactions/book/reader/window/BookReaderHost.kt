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
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import app.katari.core.platform.PlatformContext
import app.katari.core.platform.currentPlatformContext
import app.katari.core.platform.power.ScreenIdleInhibitor
import app.katari.core.platform.share.ShareSheet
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
import app.katari.entry.interactions.reader.settings.BookDocumentReaderSettings
import app.katari.entry.interactions.reader.window.BookReader
import app.katari.entry.interactions.reader.window.BookReaderWindowRequest
import app.katari.entry.interactions.source.EntryChildWebViewActions
import app.katari.entry.interactions.viewer.window.ViewerNavigation
import app.katari.entry.interactions.viewer.window.ViewerWindow
import app.katari.entry.viewer.chrome.ui.window.KeepScreenAwake
import app.katari.entry.viewer.chrome.ui.window.ViewerFullScreen
import app.katari.entry.viewer.chrome.ui.window.rememberReaderPointer
import app.katari.presentation.kit.feedback.rememberScreenMessages
import app.katari.presentation.kit.shortcut.LocalKeyboardShortcuts
import app.katari.presentation.kit.window.LocalWindowFullScreen
import app.katari.presentation.kit.window.ReportScreenTitle
import dev.zacsweers.metro.Inject
import tachiyomi.i18n.*
import tachiyomi.i18n.text.joinToLine
import tachiyomi.presentation.core.i18n.stringResource

/**
 * The [BookReader] of every platform: opening the chapter, then the reader over it, for as long as the screen it fills
 * is open. It follows that screen's lifecycle and gives the window what it has use for: a title, shortcuts
 * ([BookReaderShortcuts]), full screen, a pointer that hides over the book and a guide to them ([BookReaderInputGuide])
 * for a desktop's, and the system's bars ([BookReaderWindowControls]) for one that is the device's screen.
 */
@Inject
internal class BookReaderHost(
    private val dependencies: BookReaderDependencies,
    private val preferences: BookDocumentReaderPreferences,
    private val screenIdleInhibitor: ScreenIdleInhibitor,
    private val shareSheet: ShareSheet? = null,
) : BookReader {
    @Composable
    override fun Content(request: BookReaderWindowRequest, navigation: ViewerNavigation, window: ViewerWindow?) {
        val latestNavigation by rememberUpdatedState(navigation)
        val context = currentPlatformContext()
        // Kept by the screen showing the reader, which can leave composition while a screen opened over it shows
        val retainedSessions = viewModel { BookDocumentReaderSessionViewModel(createSavedStateHandle()) }
        var opened by remember(request) {
            // Shown again, the reader takes up its retained sessions, or after the process died the chapter it had
            // moved on to, without going through the open flow again
            val retained = OpenedBook(BookReaderRequest(request.entryId, request.chapterId), sessionToken = null)
                .takeIf { retainedSessions.restoredChapterId != null }
            mutableStateOf(retained)
        }
        ViewerFullScreen(LocalWindowFullScreen.current) {
            val book = opened
            if (book != null) {
                Reader(book, retainedSessions, context, latestNavigation, window)
            } else {
                OpenFlow(request, context, latestNavigation) { opened = it }
            }
        }
    }

    @Composable
    private fun OpenFlow(
        request: BookReaderWindowRequest,
        context: PlatformContext,
        navigation: ViewerNavigation,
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
                        "No screen shows the book reader ${processor.id}"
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
        )
    }

    @Composable
    private fun Reader(
        book: OpenedBook,
        retainedSessions: BookDocumentReaderSessionViewModel,
        context: PlatformContext,
        navigation: ViewerNavigation,
        window: ViewerWindow?,
    ) {
        var generation by remember { mutableIntStateOf(0) }
        key(generation) {
            val scope = rememberCoroutineScope()
            val messages = rememberScreenMessages()
            val reopening = remember { ReopenFlag() }
            val host = remember(context, window) {
                val webViewActions = webViewActions(navigation)
                BookDocumentReaderHost(
                    context = context,
                    webViewActions = webViewActions.offered,
                    showMessage = { message, long -> messages.show(message, long) },
                    onClose = navigation::close,
                    onOpenEntry = { navigation.openEntry(book.request.entryId) },
                    onOpenRelated = navigation::openRelatedEntry,
                    onChildWebViewAction = { action, resolution, title ->
                        webViewActions.perform(context, action, resolution, title)
                    },
                    onOpenDefaultSettings = { navigation.openSettings(BookDocumentReaderSettings.SURFACE_ID) },
                    onOpenTextRules = navigation::openTextRules,
                    onReopen = {
                        reopening.value = true
                        generation++
                    },
                    onTranslationPopupBoundsChanged = { bounds -> window?.keepSelectionToolbarOff(bounds) },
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
                    if (state.singleTitle) state.entryTitle else joinToLine(state.entryTitle, state.window.current.name)
                },
            )
            val state = controller.readerState
            val guideDue = bookInputGuideDue(preferences, shown = state != null)
            // Nothing but the book shows: no menu, and no sheet or dialog, which back would close
            val overBook = state != null && !state.chromeVisible && !controller.handlesBack &&
                controller.pendingHiddenText == null
            val pointer = rememberReaderPointer(hidesWhenStill = overBook && !guideDue, zoomsAboutPointer = false)
            Box(modifier = Modifier.fillMaxSize().then(pointer)) {
                // Until the reader reads on, back returns to where a link was followed from instead of leaving the book;
                // shortcuts have a key of their own for it. Composed first, so what is open over the book closes before.
                NavigationBackHandler(
                    state = rememberNavigationEventState(NavigationEventInfo.None),
                    isBackEnabled = LocalKeyboardShortcuts.current == null && controller.backReturnsFromJump,
                    onBackCompleted = controller::returnToJumpOrigin,
                )
                BookDocumentReaderContent(controller, host, dependencies)
                BookReaderShortcuts(controller, LocalWindowFullScreen.current, enabled = state != null && !guideDue)
                if (guideDue) BookReaderInputGuide(preferences)
            }
            if (window != null) BookReaderWindowControls(window, controller)
        }
    }

    private fun webViewActions(navigation: ViewerNavigation) = EntryChildWebViewActions(
        linkOpener = dependencies.linkOpener,
        shareSheet = shareSheet,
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
 * Tells [controller] when the screen showing the reader comes and goes. Leaving it saves where the
 * reader is, unless [persistOnLeave] says it was saved already.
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
