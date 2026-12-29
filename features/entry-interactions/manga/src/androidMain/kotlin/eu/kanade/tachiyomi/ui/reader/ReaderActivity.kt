package eu.kanade.tachiyomi.ui.reader

import android.annotation.SuppressLint
import android.app.assist.AssistContent
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Rect
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.core.content.getSystemService
import androidx.core.graphics.Insets
import androidx.core.net.toUri
import androidx.core.transition.doOnEnd
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import app.katari.core.metro.metroGraph
import app.katari.entry.interactions.manga.R
import app.katari.entry.interactions.manga.reader.settings.MangaReaderSettingsBindings
import app.katari.entry.interactions.manga.reader.text.interaction.MangaReaderTextInteraction
import app.katari.entry.interactions.manga.reader.text.session.MangaTextProcessAheadPolicy
import app.katari.entry.interactions.manga.reader.text.ui.MangaReaderTextFeatures
import app.katari.entry.interactions.media.session.ViewerScreenNames
import app.katari.entry.interactions.reader.eink.EInkRefreshState
import app.katari.entry.interactions.reader.eink.ReaderEInkScreen
import app.katari.entry.interactions.reader.image.toReaderShareIntent
import app.katari.entry.interactions.reader.settings.MangaReaderSettings
import app.katari.entry.interactions.reader.settings.ReaderOrientation
import app.katari.entry.interactions.reader.settings.ReadingMode
import app.katari.entry.interactions.reader.settings.activityOrientation
import app.katari.entry.interactions.runtime.EntryInteractionActivity
import app.katari.entry.interactions.runtime.EntryInteractionActivityGraph
import app.katari.entry.interactions.runtime.keepEntryInteractionAwake
import app.katari.entry.interactions.runtime.rememberEntryInteractionLinkOpening
import app.katari.entry.interactions.runtime.rememberEntryInteractionTextClipboard
import app.katari.entry.interactions.source.EntryChildWebViewAction
import app.katari.entry.interactions.source.EntryChildWebViewResolution
import app.katari.entry.interactions.source.entryChildWebViewActions
import app.katari.entry.interactions.source.openEntry
import app.katari.entry.interactions.source.openRelatedEntry
import app.katari.entry.viewer.chrome.ui.position.ReaderPageIndicator
import app.katari.entry.viewer.chrome.ui.position.ReaderUnderPages
import app.katari.entry.viewer.settings.navigation.openViewerSettings
import app.katari.presentation.kit.dialog.ProgressDialog
import app.katari.presentation.kit.feedback.ScreenMessagesHost
import app.katari.telemetry.NamedScreen
import app.katari.tts.ui.playback.ShortFormSpeechFailure
import com.google.android.material.transition.platform.MaterialContainerTransform
import dev.zacsweers.metrox.viewmodel.ViewModelGraph
import eu.kanade.presentation.reader.ReaderChapterNavigationSheet
import eu.kanade.presentation.reader.ReaderContentOverlay
import eu.kanade.presentation.reader.ReaderPageActionsDialog
import eu.kanade.presentation.reader.appbars.ReaderAppBars
import eu.kanade.presentation.reader.appbars.ReaderMenuBounds
import eu.kanade.presentation.reader.components.ChapterNavigatorType
import eu.kanade.tachiyomi.ui.reader.ReaderViewModel.SetAsCoverResult.AddToLibraryFirst
import eu.kanade.tachiyomi.ui.reader.ReaderViewModel.SetAsCoverResult.Error
import eu.kanade.tachiyomi.ui.reader.ReaderViewModel.SetAsCoverResult.Success
import eu.kanade.tachiyomi.ui.reader.model.ReaderChapter
import eu.kanade.tachiyomi.ui.reader.model.ReaderPage
import eu.kanade.tachiyomi.ui.reader.model.ViewerChapters
import eu.kanade.tachiyomi.ui.reader.screen.MangaReaderController
import eu.kanade.tachiyomi.ui.reader.screen.MangaReaderScreen
import eu.kanade.tachiyomi.ui.reader.screen.MangaReaderScreenHost
import eu.kanade.tachiyomi.ui.reader.setting.toViewer
import eu.kanade.tachiyomi.ui.reader.startup.ReaderStartupErrorScreen
import eu.kanade.tachiyomi.ui.reader.startup.ReaderStartupLoadingScreen
import eu.kanade.tachiyomi.ui.reader.startup.ReaderStartupState
import eu.kanade.tachiyomi.ui.reader.viewer.ReaderProgressIndicator
import eu.kanade.tachiyomi.ui.reader.viewer.Viewer
import eu.kanade.tachiyomi.ui.reader.viewer.key.readerKeyCommand
import eu.kanade.tachiyomi.util.system.DeviceUtil
import eu.kanade.tachiyomi.util.system.toast
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.sample
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import logcat.LogPriority
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.core.common.util.lang.launchNonCancellable
import tachiyomi.core.common.util.lang.withUIContext
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.i18n.*
import tachiyomi.i18n.context.stringResource
import tachiyomi.presentation.core.util.collectAsState
import kotlin.time.Duration.Companion.seconds
import androidx.compose.ui.input.key.KeyEvent as ComposeKeyEvent

class ReaderActivity : EntryInteractionActivity(), NamedScreen {
    override val shownScreenName get() = ViewerScreenNames.MANGA_READER

    companion object {
        private val ARROW_KEYS = setOf(
            KeyEvent.KEYCODE_DPAD_LEFT,
            KeyEvent.KEYCODE_DPAD_UP,
            KeyEvent.KEYCODE_DPAD_RIGHT,
            KeyEvent.KEYCODE_DPAD_DOWN,
        )

        private const val EXTRA_MANGA = "manga"
        private const val EXTRA_CHAPTER = "chapter"
        private const val EXTRA_PAGE = "page"

        fun newIntent(context: Context, entry: Entry, chapter: EntryChapter, pageIndex: Int? = null): Intent {
            return Intent(context, ReaderActivity::class.java).apply {
                putExtra(EXTRA_MANGA, entry.id)
                putExtra(EXTRA_CHAPTER, chapter.id)
                pageIndex?.let { putExtra(EXTRA_PAGE, it) }
                addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
        }
    }

    private val preferences by lazy { metroGraph<EntryInteractionActivityGraph>().readerBasePreferences }
    private val chapterWebViewActions by lazy { entryChildWebViewActions() }

    internal val uiPreferences by lazy { metroGraph<MangaReaderGraph>().uiPreferences }

    internal lateinit var views: ReaderActivityViews

    internal val viewModel by viewModels<ReaderViewModel> { metroGraph<ViewModelGraph>().metroViewModelFactory }

    /** Settings for the opened entry; available once the entry is loaded. */
    internal val readerSettings: MangaReaderSettingsBindings
        get() = viewModel.readerSettings

    /**
     * Configuration at reader level, like background color or forced orientation.
     */
    private var config: ReaderConfig? = null

    private lateinit var systemBars: ReaderSystemBars
    private var readerBackgroundColor: Int? = null

    private var loadingIndicator: ReaderProgressIndicator? = null

    internal lateinit var controller: MangaReaderController
        private set

    // The View viewer showing the pages (pager, webtoon, ...), which this activity makes and the controller owns
    private val viewer: Viewer? get() = if (::controller.isInitialized) controller.viewer.value as Viewer? else null
    private var appliedRuntimeSettings: ReaderRuntimeSettings? = null

    private val byRemote by lazy { DeviceUtil.isTv(this) }

    /** Whether the arrow held now moved the frame as it went down, so its release turns no page. */
    private var arrowMovedFrame = false

    /**
     * Called when the activity is created. Initializes the presenter and configuration.
     */
    override fun onCreate(savedInstanceState: Bundle?) {
        val activityGraph = metroGraph<EntryInteractionActivityGraph>()
        registerReaderSecureScreen(activityGraph.readerBasePreferences, activityGraph.securityPreferences)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            overrideActivityTransition(
                OVERRIDE_TRANSITION_OPEN,
                R.anim.shared_axis_x_push_enter,
                R.anim.shared_axis_x_push_exit,
            )
        } else {
            @Suppress("DEPRECATION")
            overridePendingTransition(R.anim.shared_axis_x_push_enter, R.anim.shared_axis_x_push_exit)
        }

        enableEdgeToEdge()
        systemBars = ReaderSystemBars(window, lifecycle)

        super.onCreate(savedInstanceState)

        views = ReaderActivityViews.inflate(layoutInflater)
        setContentView(views.root)

        if (!viewModel.hasValidArgs) {
            finish()
            return
        }

        controller = MangaReaderController(
            viewModel = viewModel,
            scope = lifecycleScope,
            eInkRefresh = EInkRefreshState(activityGraph.readerEInkPreferences, activityGraph.eInkPanel),
            overlayOrigin = {
                val origin = IntArray(2).also(views.composeOverlay::getLocationInWindow)
                origin[0].toFloat() to origin[1].toFloat()
            },
            onChaptersSet = { views.readerContainer.removeView(loadingIndicator) },
        )
        val host = screenHost(activityGraph)
        views.composeOverlay.setReaderComposeContent {
            // The activity is no navigation screen, which would bring messages of its own
            ScreenMessagesHost {
                ReaderEInkScreen(controller.eInkRefresh) { MangaReaderScreen(controller, host) }
            }
        }

        viewModel.state
            .map { it.menuVisible }
            .distinctUntilChanged()
            .onEach { applySystemBars() }
            .launchIn(lifecycleScope)
        viewModel.settingsBindings
            .filterNotNull()
            .distinctUntilChanged()
            .onEach { settings -> config = ReaderConfig(settings) }
            .launchIn(lifecycleScope)

        // Finish when incognito mode is disabled
        preferences.incognitoMode.changes()
            .drop(1)
            .onEach { if (!it) finish() }
            .launchIn(lifecycleScope)

        viewModel.state
            .map { state ->
                state.manga?.let { manga ->
                    ReaderRuntimeSettings(
                        entryId = manga.id,
                        readingMode = state.effectiveReadingMode,
                        orientation = state.effectiveOrientation,
                    )
                }
            }
            .distinctUntilChanged()
            .filterNotNull()
            .onEach(::applyRuntimeSettings)
            .launchIn(lifecycleScope)
    }

    private fun screenHost(graph: EntryInteractionActivityGraph) = MangaReaderScreenHost(
        context = this,
        sharedSettingsRegistry = graph.readerSharedSettingsRegistry,
        webViewActions = chapterWebViewActions.offered,
        deviceControls = metroGraph<MangaReaderGraph>().viewerDeviceControls,
        onNavigateUp = onBackPressedDispatcher::onBackPressed,
        onClose = ::finish,
        onOpenEntry = ::openMangaScreen,
        onOpenRelated = ::openRelatedEntry,
        onOpenWebView = ::launchChapterWebViewAction,
        onOpenDefaultSettings = { openViewerSettings(MangaReaderSettings.PROVIDER_ID) },
        textLayer = { menuVisible, menuBounds ->
            MangaReaderTextFeatures(
                controller = controller,
                menuVisible = menuVisible,
                menuBounds = menuBounds,
                openLink = rememberEntryInteractionLinkOpening(),
                clipboard = rememberEntryInteractionTextClipboard(),
            )
        },
    )

    /**
     * Called when the activity is destroyed. Cleans up the viewer, configuration and any view.
     */
    override fun onDestroy() {
        systemBars.release()
        super.onDestroy()
        if (::controller.isInitialized) controller.destroy()
        config = null
    }

    override fun onStop() {
        controller.onStopped()
        super.onStop()
    }

    override fun onPause() {
        controller.onPaused()
        super.onPause()
    }

    // The system bars are applied again on resume and on focus, as rotations and other windows can show them
    override fun onResume() {
        super.onResume()
        controller.onResumed()
        applySystemBars()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) applySystemBars()
    }

    override fun onProvideAssistContent(outContent: AssistContent) {
        super.onProvideAssistContent(outContent)
        controller.chapterWebView?.url?.let { outContent.webUri = it.toUri() }
    }

    // The reader slides out the way it slid in
    override fun finish() {
        super.finish()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            overrideActivityTransition(
                OVERRIDE_TRANSITION_CLOSE,
                R.anim.shared_axis_x_pop_enter,
                R.anim.shared_axis_x_pop_exit,
            )
        } else {
            @Suppress("DEPRECATION")
            overridePendingTransition(R.anim.shared_axis_x_pop_enter, R.anim.shared_axis_x_pop_exit)
        }
    }

    // Ahead of the views, so the arrows never move focus instead
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val handled = handleAutoScrollKeyEvent(event) ||
            handleArrowOnPageButton(event) ||
            (viewer?.handleKeyEvent(event) ?: false) ||
            handleRemoteOk(event) ||
            handleReaderKeyEvent(event)
        return handled || super.dispatchKeyEvent(event)
    }

    // A remote's arrows go between the buttons a page offers, such as Retry, and past the last of them turn the page
    private fun handleArrowOnPageButton(event: KeyEvent): Boolean {
        val pages = viewer?.getView() ?: return false
        if (!byRemote || event.keyCode !in ARROW_KEYS) return false
        if (event.action == KeyEvent.ACTION_DOWN) {
            val before = pages.framedArea()
            controller.bars?.passing = before != null
            if (before != null) pages.dispatchKeyEvent(event)
            // Compose takes the arrow at the last button too, so what it moved tells
            arrowMovedFrame = pages.framedArea() != before
        }
        return arrowMovedFrame
    }

    /** Where the framed button of these pages is, or null without one. */
    private fun View.framedArea(): Rect? = findFocus()?.let { focused -> Rect().also(focused::getFocusedRect) }

    // A remote's OK, with nothing framed, goes to what a page or message offers, or else to the bars, as Tab does
    private fun handleRemoteOk(event: KeyEvent): Boolean {
        val bars = controller.bars ?: return false
        val pages = viewer?.getView()
        if (pages?.hasFocus() == true) return false
        return bars.takeOk(ComposeKeyEvent(event)) {
            if (pages?.requestFocus(View.FOCUS_FORWARD) != true) bars.goToOfferOrBars()
        }
    }

    // The reader's shared keys run as the key comes back up, as Android's buttons do
    private fun handleReaderKeyEvent(event: KeyEvent): Boolean {
        if (viewer == null || controller.bars?.arrowsLeaveContent == true) return false
        val command = readerKeyCommand(ComposeKeyEvent(event)) ?: return false
        if (event.action == KeyEvent.ACTION_UP) controller.onKeyCommand(command)
        return true
    }

    /**
     * Dispatches a generic motion event. If the viewer doesn't handle it, call the default
     * implementation.
     */
    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
        val handled = viewer?.handleGenericMotionEvent(event) ?: false
        return handled || super.dispatchGenericMotionEvent(event)
    }

    private fun applySystemBars() {
        val settings = viewModel.settingsBindings.value
        systemBars.apply(
            menuVisible = viewModel.state.value.menuVisible,
            keepStatusBarVisible = settings?.showStatusBar?.state?.value?.effectiveValue == true,
            keepNavigationBarVisible = settings?.showNavigationBar?.state?.value?.effectiveValue == true,
            readerBackgroundColor = readerBackgroundColor,
        )
    }

    /**
     * Called from the presenter when a manga is ready. Used to instantiate the appropriate viewer.
     */
    private fun applyRuntimeSettings(settings: ReaderRuntimeSettings) {
        val previousSettings = appliedRuntimeSettings
        when (settings.changeFrom(previousSettings)) {
            ReaderRuntimeSettings.Change.RecreateViewer -> updateViewer()
            ReaderRuntimeSettings.Change.UpdateOrientation -> setOrientation(settings.orientation)
            ReaderRuntimeSettings.Change.None -> Unit
        }
        appliedRuntimeSettings = settings
    }

    private fun updateViewer() {
        val prevViewer = viewer
        val newViewer = ReadingMode.toViewer(viewModel.getMangaReadingMode(), this)

        if (window.sharedElementEnterTransition is MaterialContainerTransform) {
            // Wait until transition is complete to avoid crash on API 26
            window.sharedElementEnterTransition.doOnEnd {
                setOrientation(viewModel.getMangaOrientation())
            }
        } else {
            setOrientation(viewModel.getMangaOrientation())
        }

        // Shown before the controller takes the viewer: it hands over chapters that have already loaded at once, and
        // that takes the indicator down, so one added after it would stay up for good
        views.readerContainer.removeView(loadingIndicator)
        loadingIndicator = ReaderProgressIndicator(this, controller.eInkRefresh).also(views.readerContainer::addView)

        controller.setViewer(newViewer)
        if (prevViewer != null) views.viewerContainer.removeAllViews()
        updateViewerInset(viewModel.readerSettings.drawUnderCutout.state.value.effectiveValue)
        views.viewerContainer.addView(newViewer.getView())

        startPostponedEnterTransition()
    }

    private fun openMangaScreen() {
        viewModel.manga?.id?.let(::openEntry)
    }

    private fun launchChapterWebViewAction(
        action: EntryChildWebViewAction,
        resolution: EntryChildWebViewResolution.Available,
    ) {
        runCatching { chapterWebViewActions.perform(this, action, resolution, viewModel.manga?.displayTitle) }
            .onFailure { toast(it.message) }
    }

    // What the viewers report and ask for, passed on to the controller

    internal fun onPageTextSurfacesChanged() = controller.onPageTextSurfacesChanged()

    /** Called from viewers before a tap is used for navigation. Returns whether translate mode consumed the tap. */
    internal fun onTextTap(event: MotionEvent): Boolean {
        val windowOrigin = IntArray(2).also(window.decorView::getLocationOnScreen)
        return controller.textInteraction.onTap(event.rawX - windowOrigin[0], event.rawY - windowOrigin[1])
    }

    internal fun onPageLongTap(page: ReaderPage) = controller.onPageLongTap(page)

    internal fun requestTransitionChapterLoad(chapter: ReaderChapter) = controller.requestTransitionChapterLoad(chapter)

    internal fun onViewerDirectManipulation() = controller.onViewerDirectManipulation()

    fun toggleMenu() = controller.toggleMenu()

    fun showMenu() = controller.setMenuVisibility(true)

    fun hideMenu() = controller.setMenuVisibility(false)

    // While auto scroll runs, the volume keys change its speed instead of turning pages
    private fun handleAutoScrollKeyEvent(event: KeyEvent): Boolean {
        if (!controller.isAutoScrollRunning || !controller.supportsAutoScroll()) return false
        val delta = when (event.keyCode) {
            KeyEvent.KEYCODE_VOLUME_DOWN -> 1
            KeyEvent.KEYCODE_VOLUME_UP -> -1
            else -> return false
        }
        if (event.action == KeyEvent.ACTION_UP) controller.changeAutoScrollSpeed(delta)
        return true
    }

    /**
     * Forces the user preferred [orientation] on the activity.
     */
    private fun setOrientation(orientation: Int) {
        val newOrientation = ReaderOrientation.fromPreference(orientation)
        if (newOrientation.activityOrientation != requestedOrientation) {
            requestedOrientation = newOrientation.activityOrientation
        }
    }

    /**
     * Keeps the viewer edge-to-edge behind system bars so showing or hiding them never resizes the page, and only
     * insets it from the display cutout when the reader must not draw there.
     */
    private fun updateViewerInset(drawUnderCutout: Boolean) {
        if (!::views.isInitialized) return
        val view = views.viewerContainer

        view.applyInsetsPadding(ViewCompat.getRootWindowInsets(view), drawUnderCutout)
        ViewCompat.setOnApplyWindowInsetsListener(view) { view, windowInsets ->
            // The window's own ones: on a TV the ones passed down add margins, which are for controls and not for pages
            view.applyInsetsPadding(ViewCompat.getRootWindowInsets(view), drawUnderCutout)
            windowInsets
        }
    }

    private fun View.applyInsetsPadding(
        windowInsets: WindowInsetsCompat?,
        drawUnderCutout: Boolean,
    ) {
        val insets = windowInsets
            ?.takeUnless { drawUnderCutout }
            ?.getInsets(WindowInsetsCompat.Type.displayCutout())
            ?: Insets.NONE

        setPadding(insets.left, insets.top, insets.right, insets.bottom)
    }

    /**
     * Class that handles the user preferences of the reader.
     */
    private inner class ReaderConfig(
        private val settings: MangaReaderSettingsBindings,
    ) {

        /*
         * Initializes the reader subscriptions.
         */
        init {
            settings.readerTheme.state
                .map { it.effectiveValue }
                .distinctUntilChanged()
                .onEach { theme ->
                    val backgroundColor = baseContext.readerPageBackgroundColor(theme)
                    views.readerContainer.setBackgroundColor(backgroundColor)
                    readerBackgroundColor = backgroundColor
                    applySystemBars()
                }
                .launchIn(lifecycleScope)

            keepEntryInteractionAwake(
                inhibitor = metroGraph<EntryInteractionActivityGraph>().screenIdleInhibitor,
                reason = stringResource(MR.strings.reader_keeps_screen_awake),
                wanted = settings.keepScreenOn.state.map { it.effectiveValue },
            )

            settings.customBrightness.state
                .map { it.effectiveValue }
                .distinctUntilChanged()
                .onEach(::setCustomBrightness)
                .launchIn(lifecycleScope)

            settings.drawUnderCutout.state
                .map { it.effectiveValue }
                .distinctUntilChanged()
                .onEach(::updateViewerInset)
                .launchIn(lifecycleScope)

            combine(
                settings.showStatusBar.state.map { it.effectiveValue }.distinctUntilChanged(),
                settings.showNavigationBar.state.map { it.effectiveValue }.distinctUntilChanged(),
            ) { _, _ -> }
                .onEach { applySystemBars() }
                .launchIn(lifecycleScope)
        }

        /**
         * Sets the custom brightness overlay according to [enabled].
         */
        private fun setCustomBrightness(enabled: Boolean) {
            if (enabled) {
                settings.customBrightnessValue.state
                    .map { it.effectiveValue }
                    .distinctUntilChanged()
                    .sample(0.1.seconds)
                    .onEach(::setCustomBrightnessValue)
                    .launchIn(lifecycleScope)
            } else {
                setCustomBrightnessValue(0)
            }
        }

        /**
         * Sets the brightness of the screen. Range is [-75, 100].
         * From -75 to -1 a semi-transparent black view is overlaid with the minimum brightness.
         * From 1 to 100 it sets that value as brightness.
         * 0 sets system brightness and hides the overlay.
         */
        private fun setCustomBrightnessValue(value: Int) {
            // Calculate and set reader brightness.
            val readerBrightness = when {
                value > 0 -> {
                    value / 100f
                }
                value < 0 -> {
                    0.01f
                }
                else -> WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
            }
            window.attributes = window.attributes.apply { screenBrightness = readerBrightness }

            viewModel.setBrightnessOverlayValue(value)
        }
    }
}
