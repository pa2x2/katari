package eu.kanade.tachiyomi.ui.reader.window

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.lifecycle.DEFAULT_ARGS_KEY
import androidx.lifecycle.HasDefaultViewModelProviderFactory
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.MutableCreationExtras
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.savedstate.savedState
import app.katari.core.platform.PlatformContext
import app.katari.core.platform.clipboard.TextClipboard
import app.katari.core.platform.currentPlatformContext
import app.katari.core.platform.link.LinkOpener
import app.katari.core.platform.power.ScreenIdleInhibitor
import app.katari.core.platform.share.ShareSheet
import app.katari.entry.interactions.manga.reader.settings.MangaReaderPreferences
import app.katari.entry.interactions.manga.reader.settings.MangaReaderSettingsBindings
import app.katari.entry.interactions.reader.eink.EInkPanel
import app.katari.entry.interactions.reader.eink.EInkRefreshState
import app.katari.entry.interactions.reader.eink.ReaderEInkPreferences
import app.katari.entry.interactions.reader.eink.ReaderEInkScreen
import app.katari.entry.interactions.reader.settings.MangaReaderSettings
import app.katari.entry.interactions.reader.window.MangaReader
import app.katari.entry.interactions.reader.window.MangaReaderRequest
import app.katari.entry.interactions.source.EntryChildWebViewActions
import app.katari.entry.interactions.viewer.window.ViewerNavigation
import app.katari.entry.interactions.viewer.window.ViewerWindow
import app.katari.entry.viewer.chrome.ui.window.KeepScreenAwake
import app.katari.entry.viewer.chrome.ui.window.ViewerFullScreen
import app.katari.entry.viewer.chrome.ui.window.rememberReaderPointer
import app.katari.entry.viewer.settings.shared.ReaderSharedSettingsRegistry
import app.katari.entry.viewer.settings.ui.device.ViewerDeviceControls
import app.katari.presentation.kit.window.LocalWindowFullScreen
import app.katari.presentation.kit.window.ReportScreenTitle
import dev.zacsweers.metro.Inject
import dev.zacsweers.metrox.viewmodel.LocalMetroViewModelFactory
import eu.kanade.tachiyomi.ui.reader.ReaderViewModel
import eu.kanade.tachiyomi.ui.reader.screen.MangaReaderController
import eu.kanade.tachiyomi.ui.reader.screen.MangaReaderScreen
import eu.kanade.tachiyomi.ui.reader.screen.MangaReaderScreenHost
import eu.kanade.tachiyomi.ui.reader.viewer.ReaderPages
import eu.kanade.tachiyomi.ui.reader.viewer.viewer
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.i18n.*
import tachiyomi.i18n.text.joinToLine
import tachiyomi.presentation.core.i18n.stringResource

/**
 * The [MangaReader] of every platform: the reader's screen over the viewer showing the pages, for as long as the screen
 * it fills is open. It follows that screen's lifecycle and gives the window what it has use for: a title, shortcuts
 * ([MangaReaderShortcuts]), full screen, a pointer that hides over the pages and a guide to them
 * ([MangaReaderInputGuide]) for a desktop's, and the system's bars, orientation, brightness and keys
 * ([MangaReaderWindowControls]) for one that is the device's screen.
 */
@Inject
internal class MangaReaderHost(
    private val sharedSettingsRegistry: ReaderSharedSettingsRegistry,
    preferenceStore: PreferenceStore,
    private val linkOpener: LinkOpener,
    private val shareSheet: ShareSheet? = null,
    private val textClipboard: TextClipboard,
    private val screenIdleInhibitor: ScreenIdleInhibitor,
    private val deviceControls: ViewerDeviceControls,
    private val eInkPreferences: ReaderEInkPreferences,
    private val eInkPanel: EInkPanel? = null,
) : MangaReader {
    private val preferences = MangaReaderPreferences(preferenceStore)

    @Composable
    override fun Content(request: MangaReaderRequest, navigation: ViewerNavigation, window: ViewerWindow?) {
        val viewModel = readerViewModel(request)
        val scope = rememberCoroutineScope()
        val controller = remember(viewModel) {
            MangaReaderController(
                viewModel = viewModel,
                scope = scope,
                eInkRefresh = EInkRefreshState(eInkPreferences, eInkPanel),
            )
        }
        DisposableEffect(controller) {
            onDispose(controller::destroy)
        }
        FollowLifecycle(controller)

        val state by viewModel.state.collectAsState()
        val context = currentPlatformContext()
        val latestNavigation by rememberUpdatedState(navigation)
        val readingMode by viewModel.effectiveReadingMode.collectAsState()
        val loaded = state.manga != null
        LaunchedEffect(controller, readingMode, loaded) {
            if (!loaded) return@LaunchedEffect
            val openPageInWebView: ((String, Long?) -> Unit)? = if (latestNavigation.webViewAvailable) {
                { url, sourceId -> latestNavigation.openWebView(url, title = null, sourceId) }
            } else {
                null
            }
            controller.setViewer(readingMode.viewer(controller, openPageInWebView))
        }
        val viewer by controller.viewer.collectAsState()

        val host = remember(controller, context) { screenHost(context, controller, latestNavigation) }
        val singleTitle by viewModel.singleTitle.title.collectAsState()
        ReportScreenTitle(
            state.manga?.displayTitle?.let { series ->
                val chapter = state.currentChapter?.chapter?.name?.takeIf { singleTitle == null }
                if (chapter == null) series else joinToLine(series, chapter)
            },
        )
        val settings = viewModel.settingsBindings.collectAsState().value
        val keepScreenOn = settings?.keepScreenOn?.state?.collectAsState()?.value?.effectiveValue == true
        KeepScreenAwake(
            active = keepScreenOn,
            reason = stringResource(MR.strings.reader_keeps_screen_awake),
            inhibitor = screenIdleInhibitor,
        )
        val fullScreen = LocalWindowFullScreen.current
        val guideDue = inputGuideDue(preferences, shown = viewer != null)
        val pointer = rememberReaderPointer(
            hidesWhenStill = !state.menuVisible && state.dialog == null && !guideDue,
            zoomsAboutPointer = true,
        )
        val pagesFocus = rememberPagesFocus()
        ViewerFullScreen(fullScreen) {
            ReaderEInkScreen(controller.eInkRefresh) {
                Box(modifier = Modifier.fillMaxSize().then(pointer)) {
                    val shown = viewer
                    if (shown != null && settings != null) {
                        ReaderPages(
                            shown,
                            settings,
                            viewModel.sessionReport,
                            modifier = Modifier.pagesFocus(pagesFocus),
                            pagesModifier = Modifier.clearOfCutout(settings),
                            tapZonesHeld = guideDue,
                        )
                    }
                    MangaReaderScreen(controller, host)
                    MangaReaderShortcuts(controller, fullScreen, enabled = shown != null && state.dialog == null)
                    if (guideDue) MangaReaderInputGuide(preferences)
                }
            }
        }
        if (window != null) MangaReaderWindowControls(window, controller, pagesFocus)
    }

    /** Keeps the pages off the camera in the screen where the person doesn't want them drawn around it. */
    @Composable
    private fun Modifier.clearOfCutout(settings: MangaReaderSettingsBindings): Modifier {
        val drawUnderCutout by settings.drawUnderCutout.state.collectAsState()
        return if (drawUnderCutout.effectiveValue || !deviceControls.hasDisplayCutout()) {
            this
        } else {
            windowInsetsPadding(WindowInsets.displayCutout)
        }
    }

    private fun screenHost(
        context: PlatformContext,
        controller: MangaReaderController,
        navigation: ViewerNavigation,
    ): MangaReaderScreenHost {
        val webViewActions = EntryChildWebViewActions(
            linkOpener = linkOpener,
            shareSheet = shareSheet,
            openWebView = navigation::openWebView.takeIf { navigation.webViewAvailable },
        )
        return MangaReaderScreenHost(
            context = context,
            sharedSettingsRegistry = sharedSettingsRegistry,
            webViewActions = webViewActions.offered,
            deviceControls = deviceControls,
            clipboard = textClipboard,
            onClose = navigation::close,
            onOpenEntry = { controller.viewModel.manga?.id?.let(navigation::openEntry) },
            onOpenRelated = navigation::openRelatedEntry,
            onOpenWebView = { action, resolution ->
                webViewActions.perform(context, action, resolution, controller.viewModel.manga?.displayTitle)
            },
            onOpenLink = { url -> linkOpener.open(context, url) },
            onOpenDefaultSettings = { navigation.openSettings(MangaReaderSettings.PROVIDER_ID) },
        )
    }
}

/** The reader's ViewModel for [request], kept by the screen showing the reader. */
@Composable
private fun readerViewModel(request: MangaReaderRequest): ReaderViewModel {
    val owner =
        checkNotNull(LocalViewModelStoreOwner.current) { "The reader shows only in a screen that keeps ViewModels" }
    val defaults =
        (owner as? HasDefaultViewModelProviderFactory)?.defaultViewModelCreationExtras ?: CreationExtras.Empty
    val extras = MutableCreationExtras(defaults).apply {
        set(
            DEFAULT_ARGS_KEY,
            savedState {
                putLong("manga", request.entryId)
                putLong("chapter", request.chapterId)
                request.pageIndex?.let { putInt("page", it) }
            },
        )
    }
    return viewModel(viewModelStoreOwner = owner, factory = LocalMetroViewModelFactory.current, extras = extras)
}

/** Tells [controller] when the screen showing the reader comes and goes. */
@Composable
private fun FollowLifecycle(controller: MangaReaderController) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle, controller) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> controller.onResumed()
                Lifecycle.Event.ON_PAUSE -> controller.onPaused()
                Lifecycle.Event.ON_STOP -> controller.onStopped()
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) controller.onPaused()
        }
    }
}
