package app.katari.entry.viewer.chrome.ui.tap

import app.katari.presentation.kit.gesture.TapZone
import app.katari.presentation.kit.gesture.TapZoneRole

/** The layout without zones, where a tap anywhere opens the menu. */
const val DISABLED_TAP_ZONES = 5

/** The tap zones of layout [mode], as the comic and book readers' tap-zone setting numbers them. */
private fun readerTapZones(mode: Int, vertical: Boolean): List<TapZone> = when (mode) {
    0 -> readerTapZones(if (vertical) 1 else 4, vertical)
    1 -> listOf(
        TapZone(.33f, .33f, .66f, .66f, TapZoneRole.Menu),
        TapZone(0f, .33f, .33f, .66f, TapZoneRole.Previous),
        TapZone(0f, 0f, 1f, .33f, TapZoneRole.Previous),
        TapZone(.66f, .33f, 1f, .66f, TapZoneRole.Next),
        TapZone(0f, .66f, 1f, 1f, TapZoneRole.Next),
    )
    2 -> listOf(
        TapZone(0f, 0f, 1f, .33f, TapZoneRole.Menu),
        TapZone(.33f, .33f, 1f, 1f, TapZoneRole.Next),
        TapZone(0f, .33f, .33f, 1f, TapZoneRole.Previous),
    )
    3 -> listOf(
        TapZone(.33f, 0f, .66f, .66f, TapZoneRole.Menu),
        TapZone(0f, 0f, .33f, 1f, TapZoneRole.Next),
        TapZone(.33f, .66f, .66f, 1f, TapZoneRole.Previous),
        TapZone(.66f, 0f, 1f, 1f, TapZoneRole.Next),
    )
    4 -> listOf(
        TapZone(.33f, 0f, .66f, 1f, TapZoneRole.Menu),
        TapZone(0f, 0f, .33f, 1f, TapZoneRole.Left),
        TapZone(.66f, 0f, 1f, 1f, TapZoneRole.Right),
    )
    else -> emptyList()
}

/**
 * The zones of layout [mode] in a viewer [vertical] or not, mirrored as [inversion] says: 1 flips them left to right,
 * 2 top to bottom, 3 both. Taps, the overlay that shows the zones and the setting's pictures of them all read these,
 * so what is shown is what a tap does.
 */
fun readerTapZones(mode: Int, vertical: Boolean, inversion: Int): List<TapZone> =
    readerTapZones(mode, vertical).map { zone ->
        zone.copy(
            left = if (inversion == 1 || inversion == 3) 1f - zone.right else zone.left,
            right = if (inversion == 1 || inversion == 3) 1f - zone.left else zone.right,
            top = if (inversion == 2 || inversion == 3) 1f - zone.bottom else zone.top,
            bottom = if (inversion == 2 || inversion == 3) 1f - zone.top else zone.bottom,
        )
    }

/** The way through the pages a zone that names a side turns, which [rightToLeft] reading swaps. */
fun TapZoneRole.turning(rightToLeft: Boolean): TapZoneRole = when (this) {
    TapZoneRole.Left -> if (rightToLeft) TapZoneRole.Next else TapZoneRole.Previous
    TapZoneRole.Right -> if (rightToLeft) TapZoneRole.Previous else TapZoneRole.Next
    TapZoneRole.Menu, TapZoneRole.Previous, TapZoneRole.Next -> this
}

/** What a tap at [x], [y], as fractions of the viewer, does; a layout without zones opens the menu everywhere. */
fun readerTapRole(mode: Int, vertical: Boolean, inversion: Int, x: Float, y: Float): TapZoneRole =
    readerTapZones(mode, vertical, inversion)
        .firstOrNull { x >= it.left && x < it.right && y >= it.top && y < it.bottom }
        ?.role
        ?: TapZoneRole.Menu
