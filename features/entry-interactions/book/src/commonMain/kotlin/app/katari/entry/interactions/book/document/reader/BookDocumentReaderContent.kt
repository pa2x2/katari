package app.katari.entry.interactions.book.document.reader

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalFocusManager
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import app.katari.entry.interactions.book.document.reader.picture.LocalBookDocumentPictureExport
import app.katari.entry.interactions.book.document.reader.rules.BookDocumentHideTextDialog
import app.katari.entry.interactions.book.document.reader.transition.LocalBookDocumentOpenLockedChapter
import app.katari.entry.interactions.book.document.reader.transition.LocalBookDocumentSignIn
import app.katari.entry.interactions.book.reader.BookReaderDependencies
import app.katari.entry.interactions.book.reader.BookReaderLoadingScreen
import app.katari.entry.interactions.book.reader.failure.BookReaderChapterHeading
import app.katari.entry.interactions.book.reader.failure.BookReaderFailureScreen
import app.katari.entry.interactions.reader.eink.ReaderEInkScreen
import app.katari.entry.interactions.reader.settings.BookTextRuleScope
import app.katari.entry.interactions.runtime.usage.ProvideReadingSessionReport
import app.katari.entry.interactions.source.EntryChildWebViewAction
import app.katari.entry.interactions.source.EntryChildWebViewResolution
import app.katari.entry.interactions.source.EntrySignInPage
import app.katari.entry.interactions.source.rememberChildUnlocking
import app.katari.entry.interactions.source.rememberEntrySignIn
import app.katari.entry.interactions.viewer.missingsource.missingSourceFix
import app.katari.entry.interactions.viewer.single.ViewedSingleTitleRequests
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * The book reader [controller] runs, filling the window: loading, the failure that kept the book from opening, or the
 * book with the dialogs it raises, held still on an e-ink screen. Back closes what is open over the book before it
 * leaves the reader.
 */
@Composable
internal fun BookDocumentReaderContent(
    controller: BookDocumentReaderController,
    host: BookDocumentReaderHost,
    dependencies: BookReaderDependencies,
) {
    val signIn = rememberEntrySignIn(
        openWebView = { signIn: EntrySignInPage ->
            controller.launchChildWebViewAction(EntryChildWebViewAction.OPEN_IN_WEB_VIEW, signIn.page)
        }.takeIf { EntryChildWebViewAction.OPEN_IN_WEB_VIEW in host.webViewActions },
        onSignedIn = controller::retryAfterSignIn,
    )
    val openLockedChapter = rememberChildUnlocking(
        unlocking = dependencies.childUnlocking,
        openWebView = { page: EntryChildWebViewResolution.Available ->
            controller.launchChildWebViewAction(EntryChildWebViewAction.OPEN_IN_WEB_VIEW, page)
        }.takeIf { EntryChildWebViewAction.OPEN_IN_WEB_VIEW in host.webViewActions },
    )
    CompositionLocalProvider(
        LocalBookDocumentSignIn provides signIn,
        LocalBookDocumentOpenLockedChapter provides openLockedChapter,
    ) {
        ProvideReadingSessionReport(controller.sessionReport) {
            BookDocumentReaderSurface(controller, host, dependencies)
        }
    }
}

@Composable
private fun BookDocumentReaderSurface(
    controller: BookDocumentReaderController,
    host: BookDocumentReaderHost,
    dependencies: BookReaderDependencies,
) {
    ReaderEInkScreen(controller.eInkRefresh) {
        // Composed before the reader, so the search and failures inside it, which register later, take back first.
        NavigationBackHandler(
            state = rememberNavigationEventState(NavigationEventInfo.None),
            isBackEnabled = controller.handlesBack,
            onBackCompleted = { val _ = controller.handleBack() },
        )
        when (val surface = controller.surfaceState) {
            BookDocumentReaderSurfaceState.Loading -> BookReaderLoadingScreen(controller.openingProgress)
            is BookDocumentReaderSurfaceState.Error -> BookDocumentReaderFailure(controller, host, surface)
            BookDocumentReaderSurfaceState.Ready -> {
                val state = controller.readerState
                val settingBindings = controller.settingBindings
                val fonts = controller.readerFonts
                if (state != null && settingBindings != null && fonts != null) {
                    val focusManager = LocalFocusManager.current
                    CompositionLocalProvider(
                        LocalBookDocumentResourceDecoding provides dependencies.resourceDecoding,
                        LocalBookDocumentPictureExport provides dependencies.imageExport,
                    ) {
                        val coordinator = controller.chapterCoordinator
                        BookDocumentReaderScreen(
                            state = state,
                            visualChapterProgression = controller.visualChapterProgression,
                            settingBindings = settingBindings,
                            fonts = fonts,
                            bookSearch = controller.bookSearch,
                            selectionCoordinator = controller.selectionCoordinator,
                            keys = controller.keys,
                            eInkRefresh = controller.eInkRefresh,
                            singleTitle = controller.singleTitle,
                            host = host,
                            dependencies = dependencies,
                            onLocation = coordinator::onLocation,
                            onViewportLocation = controller.jumpHistory::observe,
                            jumpHistory = controller.jumpHistory,
                            onReturn = controller::returnToJumpOrigin,
                            onReadAgain = coordinator::startOver,
                            onChapterBoundaryReached = { coordinator.loadChapter(it, activate = false, retry = true) },
                            onTransitionRetry = { coordinator.loadChapter(it, activate = false, retry = true) },
                            onChapterEndObservation = coordinator::onChapterEndObservation,
                            onNavigationSelected = { target ->
                                focusManager.clearFocus(force = true)
                                controller.selectNavigationTarget(target)
                            },
                            onRevealSearchMatch = { coordinator.revealSearchMatch(it.sectionKey, it.match.start) },
                            onBookSearchResultSelected = { target ->
                                focusManager.clearFocus(force = true)
                                coordinator.selectNavigationTarget(target, rememberOrigin = false)
                            },
                            onChromeToggle = controller::toggleChrome,
                            onChromeHide = { controller.setChromeVisible(false) },
                            onUserScrollStarted = {
                                controller.dismissProgressOffer()
                                coordinator.onUserScrollStarted()
                            },
                            onReadOn = controller.jumpHistory::readOn,
                            onNavigationVisibilityChange = controller::setNavigationVisible,
                            onSettingsVisibilityChange = controller::setSettingsVisible,
                            onChildWebViewAction = controller::launchChildWebViewAction,
                            onToggleBookmark = controller::toggleCurrentChapterBookmark,
                            onHideText = controller::requestHideText,
                            snackbarHostState = controller.snackbarHostState,
                            progressOffer = controller.progressOffer,
                            onGoToProgressOffer = controller::goToProgressOffer,
                            onDismissProgressOffer = controller::dismissProgressOffer,
                            onAnchorMissing = {
                                controller.showReaderFeedback(MR.strings.book_document_anchor_missing)
                            },
                            onInternalLinkClick = coordinator::navigateLink,
                            onExternalLinkClick = controller::confirmExternalLink,
                            onAuxiliaryDismiss = coordinator::dismissAuxiliarySection,
                            onChapterSelectionRetry = coordinator::retryChapterSelection,
                            onChapterSelectionDismiss = coordinator::dismissChapterSelection,
                        )
                    }
                }
            }
        }
        BookDocumentReaderDialogs(controller)
        ViewedSingleTitleRequests(controller.singleTitle, host.onOpenEntry, host.onOpenRelated)
    }
}

@Composable
private fun BookDocumentReaderFailure(
    controller: BookDocumentReaderController,
    host: BookDocumentReaderHost,
    surface: BookDocumentReaderSurfaceState.Error,
) {
    val sourceChapter = surface.sourceChapter
    val webView = remember(sourceChapter) { sourceChapter?.let(controller::resolveFailureWebView) }
    val signIn = remember(sourceChapter) { sourceChapter?.let(controller::resolveFailureSignIn) }
    val heading by produceState<BookReaderChapterHeading?>(null) { value = controller.loadFailureHeading() }
    val fix = surface.missingSource?.let { missingSourceFix(it, onFixed = controller::retryOpen) }
    BookReaderFailureScreen(
        reason = surface.reason,
        message = surface.message,
        heading = heading,
        onClose = host.onClose,
        onRetry = controller::retryOpen.takeIf { surface.canRetry },
        sourceName = sourceChapter?.sourceName?.takeIf { sourceChapter.inSourceWords },
        onOpenWebView = webView?.let {
            { controller.launchChildWebViewAction(EntryChildWebViewAction.OPEN_IN_WEB_VIEW, it) }
        },
        signIn = signIn,
        onSignIn = LocalBookDocumentSignIn.current,
        fix = fix,
    )
}

@Composable
private fun BookDocumentReaderDialogs(controller: BookDocumentReaderController) {
    controller.pendingHiddenText?.let { text ->
        val session = controller.currentSession()
        if (session == null) {
            SideEffect(controller::dismissHideText)
        } else {
            val owner = session.owner
            BookDocumentHideTextDialog(
                selectedText = text,
                series = BookTextRuleScope.Series(owner.source, owner.url, owner.displayTitle),
                source = BookTextRuleScope.Source(owner.source, session.sourceName ?: owner.source.toString()),
                onSave = controller::addTextRules,
                onDismiss = controller::dismissHideText,
            )
        }
    }
    controller.pendingExternalLink?.let { url ->
        BookDocumentExternalLinkDialog(
            host = externalLinkHost(url).orEmpty(),
            onOpen = controller::openPendingExternalLink,
            onDismiss = controller::dismissExternalLink,
        )
    }
    controller.pendingRemoteResourceConsent?.let { pending ->
        BookRemoteResourceConsentDialog(
            pending = pending,
            onAllow = { controller.resolveRemoteResourceConsent(allow = true) },
            onBlock = { controller.resolveRemoteResourceConsent(allow = false) },
        )
    }
}
