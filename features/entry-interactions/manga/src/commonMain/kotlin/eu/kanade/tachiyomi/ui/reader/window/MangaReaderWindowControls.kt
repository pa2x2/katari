package eu.kanade.tachiyomi.ui.reader.window

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import app.katari.entry.interactions.manga.reader.settings.MangaReaderSettingsBindings
import app.katari.entry.interactions.reader.settings.ReaderOrientation
import app.katari.entry.interactions.viewer.window.ViewerBars
import app.katari.entry.interactions.viewer.window.ViewerWindow
import app.katari.presentation.kit.content.PageBackground
import app.katari.presentation.kit.focus.workedByRemote
import eu.kanade.tachiyomi.ui.reader.screen.MangaReaderController
import eu.kanade.tachiyomi.ui.reader.screen.brightness
import eu.kanade.tachiyomi.ui.reader.viewer.pageBackground

/** Has [window] follow the reader: its settings for the screen, its menu and its keys ([MangaReaderWindowKeys]). */
@Composable
internal fun MangaReaderWindowControls(window: ViewerWindow, controller: MangaReaderController, pages: PagesFocus) {
    val viewModel = controller.viewModel
    val state by viewModel.state.collectAsState()
    val settings by viewModel.settingsBindings.collectAsState()
    val bars = settings.bars(menuVisible = state.menuVisible)
    DisposableEffect(window, bars) {
        window.showBars(bars)
        onDispose {}
    }
    if (state.manga != null) {
        val orientation = ReaderOrientation.fromPreference(state.effectiveOrientation)
        SideEffect { window.turnTo(orientation) }
    }
    val brightness = settings?.brightness() ?: 0
    DisposableEffect(window, brightness) {
        window.setBrightness(
            when {
                brightness > 0 -> brightness / 100f
                brightness < 0 -> DARKEST
                else -> null
            },
        )
        onDispose {}
    }
    val webPage = controller.chapterWebView?.url
    SideEffect { window.setWebPage(webPage) }

    val byRemote = workedByRemote()
    val keys = remember(controller, pages, byRemote) { MangaReaderWindowKeys(controller, pages, byRemote) }
    DisposableEffect(window, keys) {
        val taken = window.takeKeys(keys::onKey)
        onDispose(taken::close)
    }
}

@Composable
private fun MangaReaderSettingsBindings?.bars(menuVisible: Boolean): ViewerBars {
    val showStatusBar = this?.showStatusBar?.state?.collectAsState()?.value?.effectiveValue == true
    val showNavigationBar = this?.showNavigationBar?.state?.collectAsState()?.value?.effectiveValue == true
    return ViewerBars(
        statusBar = menuVisible || showStatusBar,
        navigationBar = menuVisible || showNavigationBar,
        contentIsLight = this?.readerTheme?.state?.collectAsState()?.value?.let { theme ->
            when (pageBackground(theme.effectiveValue)) {
                PageBackground.White -> true
                PageBackground.Gray, PageBackground.Black -> false
                PageBackground.Automatic -> null
            }
        },
        overPictures = true,
    )
}

// Under 0 the pages are dimmed over this
private const val DARKEST = 0.01f
