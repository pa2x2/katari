package app.katari.entry.viewer.chrome.ui.tap

import tachiyomi.i18n.*

/** The names of the mirrorings of a tap layout, by the value [readerTapRegions] takes as its inversion. */
val readerTapInversionLabels = listOf(
    MR.strings.tapping_inverted_none,
    MR.strings.tapping_inverted_horizontal,
    MR.strings.tapping_inverted_vertical,
    MR.strings.tapping_inverted_both,
)

/** The names of the tap layouts, by the value [readerTapRegions] takes as its mode. */
val readerTapZoneLabels = listOf(
    MR.strings.automatic_nav,
    MR.strings.l_nav,
    MR.strings.kindlish_nav,
    MR.strings.edge_nav,
    MR.strings.right_and_left_nav,
    MR.strings.disabled_nav,
)
