package eu.kanade.tachiyomi.ui.reader.viewer.tap

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateSetOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import app.katari.entry.interactions.manga.reader.settings.MangaReaderSettingsBindings
import app.katari.entry.viewer.chrome.ui.tap.readerTapZones
import app.katari.entry.viewer.chrome.ui.tap.turning
import app.katari.presentation.kit.gesture.TapZoneOverlay
import eu.kanade.tachiyomi.ui.reader.model.ReaderPage
import eu.kanade.tachiyomi.ui.reader.viewer.current

/**
 * The tap zones of a viewer, shown over its pages for a moment so a reader learns where to tap: when the viewer opens
 * if the setting asks for it or the reader has never seen them, and whenever the zones or their inversion change.
 * They wait for a page to lie over. The first touch, click or wheel turn over the pages, or a reader key, hides them
 * again.
 */
@Stable
internal class ReaderTapZones(private val settings: MangaReaderSettingsBindings) {
    /** Whether the zones are to show, as soon as there is a page to show them over. */
    var due by mutableStateOf(false)
        private set

    private var seen = false
    private var showing = false
    private val drawnPages = mutableStateSetOf<ReaderPage>()

    fun isDrawn(page: ReaderPage): Boolean = page in drawnPages

    internal fun onZonesChanged() {
        val show = if (seen) {
            true
        } else {
            seen = true
            settings.showNavigationOverlayNewUser.current || settings.showNavigationOverlayOnStart.current
        }
        if (show) due = true
    }

    internal fun onShown() {
        showing = true
        if (settings.showNavigationOverlayNewUser.current) settings.showNavigationOverlayNewUser.setProfileValue(false)
    }

    /** Hides the zones if they show; those still waiting for a page have taught nothing yet and stay due. */
    fun hide() {
        if (!showing) return
        showing = false
        due = false
    }

    /** Knows [page] as one the zones can lie over while it stays composed and is [drawn]. */
    @Composable
    fun FollowPage(page: ReaderPage, drawn: Boolean) {
        if (!drawn) return
        DisposableEffect(page) {
            drawnPages += page
            onDispose { drawnPages -= page }
        }
    }
}

/** Tells [zones] each time the viewer's zones, [mode] mirrored by [inversion], change. */
@Composable
internal fun FollowTapZoneSettings(zones: ReaderTapZones, mode: Int, inversion: Int) {
    LaunchedEffect(zones, mode, inversion) { zones.onZonesChanged() }
}

/** Hides [zones] at the first press or wheel turn, without taking either from the pages. */
internal fun Modifier.hidesTapZones(zones: ReaderTapZones): Modifier = pointerInput(zones) {
    awaitPointerEventScope {
        while (true) {
            val type = awaitPointerEvent(PointerEventPass.Initial).type
            if (type == PointerEventType.Press || type == PointerEventType.Scroll) zones.hide()
        }
    }
}

/**
 * Draws [zones] while they are due over [page], the page being read or null where a chapter transition is, once its
 * picture is there and unless they are [held]: the regions of [mode], mirrored by [inversion], in a viewer [vertical]
 * or not, each named by the way it turns the pages when read [rightToLeft] or not.
 */
@Composable
internal fun ReaderTapZonesOverlay(
    zones: ReaderTapZones,
    page: () -> ReaderPage?,
    mode: Int,
    vertical: Boolean,
    rightToLeft: Boolean,
    inversion: Int,
    held: Boolean,
    modifier: Modifier = Modifier,
) {
    val tapZones = remember(mode, vertical, rightToLeft, inversion) {
        readerTapZones(mode, vertical, inversion).map { it.copy(role = it.role.turning(rightToLeft)) }
    }
    // Asked for only while the zones are due, or every page a strip scrolls past would compose them again. A layout
    // without zones stays due, so the reader still sees the zones once they turn some on
    val visible = zones.due && !held && tapZones.isNotEmpty() && page()?.let(zones::isDrawn) == true
    LaunchedEffect(zones, visible) { if (visible) zones.onShown() }
    TapZoneOverlay(tapZones, visible, modifier)
}
